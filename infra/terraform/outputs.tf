output "site_url" {
  value = "https://${var.domain_name}"
}
output "ecr_repository_url" {
  value = aws_ecr_repository.app.repository_url
}
output "ecs_cluster_name" {
  value = aws_ecs_cluster.main.name
}
output "ecs_service_name" {
  value = aws_ecs_service.app.name
}
output "ecs_task_family" {
  value = aws_ecs_task_definition.app.family
}
output "ecs_migration_task_family" {
  value = aws_ecs_task_definition.migration.family
}
output "ecs_migration_task_definition" {
  value = aws_ecs_task_definition.migration.arn
}
output "private_subnet_ids" {
  value = [for subnet in aws_subnet.app : subnet.id]
}
output "app_security_group_id" {
  value = aws_security_group.app.id
}
output "github_deploy_role_arn" {
  value = aws_iam_role.github_deploy.arn
}
output "rds_endpoint" {
  value = aws_db_instance.main.endpoint
}
output "admin_secret_arn" {
  value = aws_secretsmanager_secret.admin.arn
}
