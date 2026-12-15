# Terraform App — Mekano Registry

Infraestrutura AWS da aplicação **Mekano Registry Service**, independente do stack de banco.

## Recursos provisionados

- IAM Role para IRSA vinculada ao ServiceAccount Kubernetes `mekano/mekano-registry-service`.
- Política inline de leitura (`secretsmanager:GetSecretValue`) restrita ao secret do banco do Registry, cujo ARN é obtido do state remoto de `terraform/database`.
- Outputs: `irsa_role_arn`, `k8s_namespace`, `k8s_service_account_name` e `db_secret_arn`.

O Registry é REST síncrono, sem broker e sem eventos. Por isso este stack **não** cria tópicos SNS, filas SQS ou DLQs — diferente do `terraform/app` do OS Service.

## Fora de escopo

- RDS e secret do banco (stack `terraform/database`).
- VPC, EKS, OIDC provider, NLB e API Gateway (repositório `mekano-shared-infra`).
- Deploy da aplicação e manifests Kubernetes.

## State

- Bucket: `mekano-terraform-state-us-east-1`
- Key: `services/registry-service/prod/app/terraform.tfstate`
- Lock: `use_lockfile = true`, criptografia habilitada.

## Uso local

```powershell
$env:AWS_PROFILE = "mekano-v4"
Set-Location terraform/app

Copy-Item backend.hcl.example backend.hcl
Copy-Item terraform.tfvars.example terraform.tfvars

terraform init -backend-config=backend.hcl
terraform fmt -check -recursive
terraform validate
terraform plan
```

## Workflow

`.github/workflows/infra-app.yml` (`workflow_dispatch`) executa `plan`, `apply` ou `destroy` no ambiente `prod`.

- `destroy` exige `confirm = destroy-prod`.
- Autenticação via OIDC com `vars.AWS_ROLE_ARN`.
- Variáveis opcionais: `AWS_REGION`, `TF_STATE_BUCKET`, `EKS_CLUSTER_NAME`, `K8S_NAMESPACE`, `K8S_SERVICE_ACCOUNT_NAME`.

Ordem de remoção completa: destruir `app` antes de `database`.
