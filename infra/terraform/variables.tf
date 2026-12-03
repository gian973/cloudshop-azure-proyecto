variable "aws_region" {
  type        = string
  description = "Región AWS para todos los recursos"
}
variable "project" {
  type    = string
  default = "cloudshop"
}
variable "environment" {
  type    = string
  default = "demo"
}
variable "profile" {
  type    = string
  default = "economico"
  validation {
    condition     = contains(["economico", "alta_disponibilidad"], var.profile)
    error_message = "profile debe ser economico o alta_disponibilidad"
  }
}
variable "domain_name" {
  type        = string
  description = "Dominio público para el ALB y certificado ACM"
}
variable "route53_zone_id" {
  type        = string
  description = "Zona hospedada existente de Route 53 para validar ACM"
}
variable "github_repository" {
  type        = string
  description = "Repositorio owner/name autorizado para el despliegue por OIDC"
}
variable "github_branch" {
  type    = string
  default = "main"
}
variable "github_environment" {
  type        = string
  default     = "aws-demo"
  description = "Entorno GitHub autorizado; debe coincidir con environment del workflow"
}
variable "github_oidc_subject" {
  type        = string
  default     = ""
  description = "Subject OIDC exacto si el repositorio usa IDs inmutables; vacio usa owner/repo y entorno"
}
variable "demo_payment_enabled" {
  type        = bool
  default     = false
  description = "Habilitar explicitamente solo para demostraciones sin cobros reales"
}
variable "seed_demo_catalog" {
  type        = bool
  default     = false
  description = "Cargar productos ficticios durante las migraciones"
}
variable "github_oidc_provider_arn" {
  type        = string
  default     = ""
  description = "ARN de un proveedor GitHub OIDC ya existente; vacío para crearlo"
}
variable "vpc_cidr" {
  type    = string
  default = "10.42.0.0/16"
}
variable "image_uri" {
  type        = string
  description = "Imagen ECR identificada por SHA de commit"
}
variable "admin_email" {
  type        = string
  description = "Correo del administrador inicial creado al iniciar la aplicación"
  validation {
    condition     = can(regex("^[^@[:space:]]+@[^@[:space:]]+\\.[^@[:space:]]+$", var.admin_email))
    error_message = "admin_email debe ser un correo válido"
  }
}
variable "start_service" {
  type        = bool
  default     = false
  description = "Activar después de ejecutar la tarea de migración y verificar la base"
}
variable "allow_destroy" {
  type        = bool
  default     = false
  description = "Permite quitar temporalmente la protección de borrado de RDS durante la limpieza"
}
