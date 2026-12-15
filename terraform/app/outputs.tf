output "irsa_role_arn" {
  description = "ARN da IAM Role (IRSA) vinculada ao ServiceAccount do Registry no EKS."
  value       = aws_iam_role.registry_service.arn
}

output "k8s_namespace" {
  description = "Namespace Kubernetes esperado na trust policy do IRSA."
  value       = var.k8s_namespace
}

output "k8s_service_account_name" {
  description = "ServiceAccount Kubernetes autorizado a assumir a role IRSA."
  value       = var.k8s_service_account_name
}

output "db_secret_arn" {
  description = "ARN do secret do banco do Registry ao qual a role tem acesso de leitura."
  value       = data.terraform_remote_state.database.outputs.db_secret_arn
}
