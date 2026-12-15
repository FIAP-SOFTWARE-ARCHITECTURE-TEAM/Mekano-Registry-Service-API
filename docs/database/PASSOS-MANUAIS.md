# Passos manuais — Mekano Registry Database

Checklist do que precisa ser feito por uma pessoa com acesso à conta AWS e ao GitHub. O código já está no repositório.

Legenda: `[ ]` pendente · `[x]` concluído

Ordem recomendada: **1 → 2 → 3 → 4 → 5 → 6 → 7**.

---

## 1. Conferir credenciais locais

- [ ] AWS CLI apontando para a conta correta:

```powershell
aws sts get-caller-identity --profile mekano-v4
```

Resultado esperado: conta `763500144003`.

- [ ] Terraform instalado (`terraform version`).

---

## 2. Provisionar a rede compartilhada (pré-requisito)

A conta nova ainda não possui a VPC `mekano-vpc`. Ela é criada pelo repositório `mekano-shared-infra`, stack `10-network`.

- [ ] No repositório `mekano-shared-infra`, cadastrar a variable `AWS_ROLE_ARN` (veja `docs/database/VARIAVEIS.md`).
- [ ] Executar o workflow **Terraform CD** com `stack=10-network`, `action=plan` e depois `action=apply`.
- [ ] **Não** usar `stack=all` nesta etapa (evita subir EKS, RDS compartilhado, API Gateway etc. e aumentar custo).
- [ ] Validar a VPC e as subnets privadas:

```powershell
aws ec2 describe-vpcs --profile mekano-v4 --region us-east-1 `
  --filters "Name=tag:Name,Values=mekano-vpc" `
  --query "Vpcs[].{VpcId:VpcId,Cidr:CidrBlock}"

aws ec2 describe-subnets --profile mekano-v4 --region us-east-1 `
  --filters "Name=vpc-id,Values=<VPC_ID>" "Name=tag:kubernetes.io/role/internal-elb,Values=1" `
  --query "Subnets[].{SubnetId:SubnetId,AZ:AvailabilityZone,Cidr:CidrBlock}"
```

Alternativa local:

```powershell
$env:AWS_PROFILE = "mekano-v4"
terraform -chdir="C:\Users\giova\projetos\FIAP\mekano-shared-infra\stacks\10-network" init
terraform -chdir="C:\Users\giova\projetos\FIAP\mekano-shared-infra\stacks\10-network" apply
```

---

## 3. Configurar variáveis no GitHub (repositório Registry)

Em **Settings → Secrets and variables → Actions → Variables**:

- [ ] `AWS_ROLE_ARN` = `arn:aws:iam::763500144003:role/mekano-github-actions-infra`
- [ ] Opcionais (já têm default no workflow): `AWS_REGION`, `TF_STATE_BUCKET`, `VPC_NAME`
- [ ] Opcional futuro: `EKS_NODES_SECURITY_GROUP_ID` (deixe vazio por enquanto)
- [ ] Remover secrets antigos, se existirem: `TF_VAR_DB_PASSWORD`, `AWS_TERRAFORM_ROLE_TO_ASSUME`
- [ ] **Não** cadastrar access keys da AWS

Detalhes em [VARIAVEIS.md](VARIAVEIS.md).

---

## 4. Validar o Terraform localmente (opcional)

```powershell
$env:AWS_PROFILE = "mekano-v4"
Set-Location terraform/database
terraform init -backend=false
terraform fmt -check -recursive
terraform validate
```

---

## 5. Primeiro provisionamento pelo GitHub Actions

- [ ] Garantir que o workflow `infra-database.yml` está na branch `main`.
- [ ] Actions → **Infra Database (Terraform)** → Run workflow → `action=plan`.
- [ ] Revisar o plano: devem aparecer apenas recursos do Registry (subnet group, SG, RDS, Secret).
- [ ] Executar `action=apply`.
- [ ] Confirmar no console/CLI:
  - RDS `mekano-registry-service-prod-db` com status `available` e `Publicly accessible: No`;
  - Secret `mekano/prod/mekano-registry-service/db` criado;
  - nova execução de `plan` sem alterações.

```powershell
aws rds describe-db-instances --profile mekano-v4 --region us-east-1 `
  --db-instance-identifier mekano-registry-service-prod-db `
  --query "DBInstances[0].{Status:DBInstanceStatus,Endpoint:Endpoint.Address,Public:PubliclyAccessible}"

aws secretsmanager describe-secret --profile mekano-v4 --region us-east-1 `
  --secret-id mekano/prod/mekano-registry-service/db `
  --query "{Name:Name,ARN:ARN}"
```

---

## 6. Consumo pelo microsserviço

O deploy do Registry deverá ler o JSON do secret `mekano/prod/mekano-registry-service/db` e usar:

```text
REGISTRY_DB_URL=jdbc:postgresql://<host>:5432/mekano_registry
REGISTRY_DB_USER=mekano_registry
REGISTRY_DB_PASSWORD=<password do secret>
```

Não é necessário publicar endpoint em SSM.

---

## 7. Testar o desprovisionamento

- [ ] Actions → **Infra Database (Terraform)** → Run workflow →
  - `action=destroy`
  - `confirm=destroy-prod`
- [ ] O workflow desabilita o `deletion_protection` do RDS e executa o `terraform destroy`.
- [ ] Confirmar remoção de RDS, SG, subnet group e secret.
- [ ] Confirmar que VPC, bucket de state e role OIDC permanecem intactos.
