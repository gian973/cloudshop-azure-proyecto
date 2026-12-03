data "aws_caller_identity" "current" {}

resource "aws_ecs_cluster" "main" {
  name = local.name
  setting {
    name  = "containerInsights"
    value = var.profile == "alta_disponibilidad" ? "enabled" : "disabled"
  }
}

locals {
  task_assume_policy = jsonencode({
    Version   = "2012-10-17"
    Statement = [{ Effect = "Allow", Principal = { Service = "ecs-tasks.amazonaws.com" }, Action = "sts:AssumeRole" }]
  })
  execution_statements = [
    { Effect = "Allow", Action = ["ecr:GetAuthorizationToken"], Resource = "*" },
    { Effect = "Allow", Action = ["ecr:BatchCheckLayerAvailability", "ecr:BatchGetImage", "ecr:GetDownloadUrlForLayer"], Resource = aws_ecr_repository.app.arn },
    { Effect = "Allow", Action = ["logs:CreateLogStream", "logs:PutLogEvents"], Resource = "${aws_cloudwatch_log_group.app.arn}:*" }
  ]
  database_url = "jdbc:mysql://${aws_db_instance.main.address}:3306/cloudshop?serverTimezone=UTC&sslMode=REQUIRED"
}

resource "aws_iam_role" "app_execution" {
  name               = "${local.name}-app-execution"
  assume_role_policy = local.task_assume_policy
}
resource "aws_iam_role_policy" "app_execution" {
  name = "${local.name}-app-execution"
  role = aws_iam_role.app_execution.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = concat(local.execution_statements, [{
      Effect = "Allow", Action = ["secretsmanager:GetSecretValue"], Resource = [aws_secretsmanager_secret.app.arn, aws_secretsmanager_secret.admin.arn]
    }])
  })
}

resource "aws_iam_role" "migration_execution" {
  name               = "${local.name}-migration-execution"
  assume_role_policy = local.task_assume_policy
}
resource "aws_iam_role_policy" "migration_execution" {
  name = "${local.name}-migration-execution"
  role = aws_iam_role.migration_execution.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = concat(local.execution_statements, [{
      Effect   = "Allow", Action = ["secretsmanager:GetSecretValue"],
      Resource = [aws_secretsmanager_secret.app.arn, aws_db_instance.main.master_user_secret[0].secret_arn]
    }])
  })
}

resource "aws_ecs_task_definition" "app" {
  family                   = local.name
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = aws_iam_role.app_execution.arn
  container_definitions = jsonencode([{
    name         = "app"
    image        = var.image_uri
    essential    = true
    portMappings = [{ containerPort = 8080, protocol = "tcp" }]
    environment = [
      { name = "DB_URL", value = local.database_url },
      { name = "DB_USERNAME", value = "cloudshop_app" },
      { name = "ADMIN_EMAIL", value = var.admin_email },
      { name = "FLYWAY_ENABLED", value = "false" },
      { name = "DEMO_PAYMENT_ENABLED", value = tostring(var.demo_payment_enabled) },
      { name = "SESSION_COOKIE_SECURE", value = "true" },
      { name = "JAVA_TOOL_OPTIONS", value = "-XX:MaxRAMPercentage=75" }
    ]
    secrets = [
      { name = "DB_PASSWORD", valueFrom = "${aws_secretsmanager_secret.app.arn}:password::" },
      { name = "ADMIN_PASSWORD", valueFrom = aws_secretsmanager_secret.admin.arn }
    ]
    logConfiguration = {
      logDriver = "awslogs"
      options   = { awslogs-group = aws_cloudwatch_log_group.app.name, awslogs-region = var.aws_region, awslogs-stream-prefix = "app" }
    }
    healthCheck = { command = ["CMD-SHELL", "wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness || exit 1"], interval = 30, timeout = 5, retries = 3, startPeriod = 60 }
  }])
  depends_on = [aws_iam_role_policy.app_execution, aws_secretsmanager_secret_version.app, aws_secretsmanager_secret_version.admin]
}

resource "aws_ecs_task_definition" "migration" {
  family                   = "${local.name}-migrate"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = aws_iam_role.migration_execution.arn
  container_definitions = jsonencode([{
    name      = "migration"
    image     = var.image_uri
    essential = true
    environment = [
      { name = "DB_URL", value = local.database_url },
      { name = "DB_USERNAME", value = "cloudshop_admin" },
      { name = "DB_NAME", value = "cloudshop" },
      { name = "APP_MIGRATION_ONLY", value = "true" },
      { name = "SPRING_MAIN_WEB_APPLICATION_TYPE", value = "none" },
      { name = "FLYWAY_ENABLED", value = "true" },
      { name = "DEMO_FLYWAY_LOCATION", value = var.seed_demo_catalog ? ",classpath:db/demo" : "" }
    ]
    secrets = [
      { name = "DB_PASSWORD", valueFrom = "${aws_db_instance.main.master_user_secret[0].secret_arn}:password::" },
      { name = "APP_DB_PASSWORD", valueFrom = "${aws_secretsmanager_secret.app.arn}:password::" }
    ]
    logConfiguration = {
      logDriver = "awslogs"
      options   = { awslogs-group = aws_cloudwatch_log_group.app.name, awslogs-region = var.aws_region, awslogs-stream-prefix = "migration" }
    }
  }])
  depends_on = [aws_iam_role_policy.migration_execution, aws_secretsmanager_secret_version.app]
}

resource "aws_ecs_service" "app" {
  name                               = local.name
  cluster                            = aws_ecs_cluster.main.id
  task_definition                    = aws_ecs_task_definition.app.arn
  desired_count                      = var.start_service ? (var.profile == "alta_disponibilidad" ? 2 : 1) : 0
  launch_type                        = "FARGATE"
  platform_version                   = "LATEST"
  availability_zone_rebalancing      = "ENABLED"
  deployment_minimum_healthy_percent = 100
  deployment_maximum_percent         = 200
  health_check_grace_period_seconds  = 90
  wait_for_steady_state              = var.start_service
  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }
  network_configuration {
    subnets          = [for subnet in aws_subnet.app : subnet.id]
    security_groups  = [aws_security_group.app.id]
    assign_public_ip = false
  }
  load_balancer {
    target_group_arn = aws_lb_target_group.app.arn
    container_name   = "app"
    container_port   = 8080
  }
  lifecycle {
    ignore_changes = [task_definition]
  }
  depends_on = [aws_lb_listener.https, aws_vpc_endpoint.interface, aws_vpc_endpoint.s3,
  aws_vpc_security_group_egress_rule.app_to_s3]
}

resource "aws_appautoscaling_target" "app" {
  count              = var.profile == "alta_disponibilidad" && var.start_service ? 1 : 0
  max_capacity       = 4
  min_capacity       = 2
  resource_id        = "service/${aws_ecs_cluster.main.name}/${aws_ecs_service.app.name}"
  scalable_dimension = "ecs:service:DesiredCount"
  service_namespace  = "ecs"
}
resource "aws_appautoscaling_policy" "cpu" {
  count              = var.profile == "alta_disponibilidad" && var.start_service ? 1 : 0
  name               = "${local.name}-cpu"
  policy_type        = "TargetTrackingScaling"
  resource_id        = aws_appautoscaling_target.app[0].resource_id
  scalable_dimension = aws_appautoscaling_target.app[0].scalable_dimension
  service_namespace  = aws_appautoscaling_target.app[0].service_namespace
  target_tracking_scaling_policy_configuration {
    target_value = 60
    predefined_metric_specification {
      predefined_metric_type = "ECSServiceAverageCPUUtilization"
    }
  }
}
