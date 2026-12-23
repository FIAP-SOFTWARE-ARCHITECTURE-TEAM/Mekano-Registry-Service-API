# Mekano Registry Service API

[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API&metric=alert_status)](https://sonarcloud.io/summary/overall?id=FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API) [![Cobertura](https://sonarcloud.io/api/project_badges/measure?project=FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API&metric=coverage)](https://sonarcloud.io/summary/overall?id=FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API)

Serviço de **cadastros**: clientes (pessoa física, CPF), veículos, catálogo de peças e serviços e usuários da equipe. Atende às rotas internas usadas pelo login e à consulta em lote de peças do Supplies. Estoque é do Supplies; OS, orçamento e pagamento são de outros serviços.

**Banco: PostgreSQL (relacional, próprio).** CPF e placa únicos, vínculo veículo-cliente e inativação em cascata dependem de integridade referencial e restrições.

Stack: Java 17, Quarkus 3.36, Maven multi-módulo, Flyway.

## Arquitetura do produto

```mermaid
flowchart LR
    U["Cliente e equipe"] -->|login| SLS["Serverless: login JWT"]
    SLS -->|REST interno| REG["Registry<br/>PostgreSQL"]
    U -->|REST com JWT| OS["OS<br/>PostgreSQL"]
    U -->|REST com JWT| BIL["Billing<br/>PostgreSQL"]
    U -->|REST com JWT| EXE["Execution<br/>DynamoDB"]
    U -->|REST com JWT| REG
    U -->|REST com JWT| SUP["Supplies<br/>PostgreSQL"]
    OS -->|"SNS os-events.fifo"| BIL
    OS -->|"SNS os-events.fifo"| EXE
    OS -->|"SNS os-events.fifo"| SUP
    BIL -->|"SQS os-inbound.fifo"| OS
    EXE -->|"SQS os-inbound.fifo"| OS
    SUP -->|"SQS os-inbound.fifo"| OS
    OS -->|REST| REG
    SUP -->|REST| REG
    REG -->|"REST (RN-031)"| OS
    BIL -->|REST| REG
    BIL -->|REST| OS
    EXE -->|REST| OS
    BIL <-->|"pagamento e webhook"| MP["Mercado Pago"]
    BIL -->|avisos| WA["Evolution API (WhatsApp)"]
    classDef atual fill:#ffd54f,stroke:#e65100,stroke-width:3px,color:#000
    class REG atual
```

## Integrações deste serviço

O Registry **não publica nem consome eventos**. Responde a chamadas REST e faz uma única chamada de saída: consulta a OS antes de excluir cliente ou peça.

```mermaid
flowchart LR
    SLS["Serverless (login)"] -->|"POST /internal/auth/**"| REG["Registry"]
    OS["OS"] -->|"clientes, veículos, peças e serviços"| REG
    BIL["Billing"] -->|"telefone do cliente"| REG
    SUP["Supplies"] -->|"POST /internal/pecas/batch"| REG
    REG -->|"GET /internal/os/nao-encerradas"| OS2["OS"]
    REG -->|"POST /auth/token/servico"| SLS
    REG --> DB[("PostgreSQL")]
```

### Exclusão de cliente e peça (RN-031)

Antes de `DELETE /clientes/{uuid}` e `DELETE /pecas/{uuid}`, o Registry consulta a OS com um token próprio (`service:registry`, guardado em cache; o token de quem chamou nunca é repassado).

| Resposta da consulta | Resultado do DELETE |
|---|---|
| Sem OS fora de Entregue e Cancelada | 204 (exclusão lógica) |
| Há OS não encerrada | **409**, nada é excluído |
| OS ou login indisponível, segredo ausente ou resposta inesperada | **503**, nada é excluído |

| Variável | Uso | Padrão local |
|---|---|---|
| `OS_API_URL` | Base da OS, com `/api/v1` | `http://localhost:8080/api/v1` |
| `AUTH_API_URL` | Base da função de login | `http://localhost:3000` |
| `REGISTRY_SERVICE_SECRET` | Segredo de `service:registry` (`mekano/<env>/auth/servico/registry`) | vazio (DELETE responde 503) |
| `REGISTRY_SERVICE_ID` | Identificador no login | `registry` |

No Compose deste repositório, sem uma OS e um login no ar, o DELETE de cliente e peça responde 503. Para testar sem eles, some o override do CI, que sobe um stub: `docker compose -f docker-compose.yml -f docker-compose.ci.yml up -d --build`.

## Saga coreografada

**Escolha:** Saga coreografada por eventos, sem orquestrador central (RN-049, ADR-010).

**Justificativa:** os serviços ficam menos acoplados, não há um orquestrador que seja ponto único de falha e a solução reaproveita o que a OS e a Execução já usavam (outbox transacional e consumidor idempotente por `eventId`). O custo é que o fluxo fica distribuído e precisa ser rastreado pelos eventos, o que é compensado com `X-Correlation-Id` e `traceparent` propagados nas mensagens.

| Passo | Eventos | Se falhar ou for desfeito | Quem compensa |
|---|---|---|---|
| 1. Abertura da OS | `OrdemDeServicoCriada` (OS) | `OSCancelada` | Execution tira a OS da fila |
| 2. Diagnóstico e orçamento | `DiagnosticoFinalizado` (OS), `OrcamentoGerado` (Billing) | `OrcamentoReprovado` ou `OrcamentoExpirado` (72 h) | OS cancela a OS (no adendo, só descarta os itens pendentes) |
| 3. Aprovação e reserva de peças | `OrcamentoAprovado` (Billing), `ReservaPecasSolicitada` (OS) | `ReservaPecasRecusada` (Supplies): peça inexistente ou inativa | OS volta a aguardar aprovação e publica `RefazerOrcamentoSolicitado`; Billing refaz o orçamento; Execution tira a OS da fila |
| 4. Finalização e cobrança | `ExecucaoFinalizada` (Execution), `OSFinalizada` (OS) | `CobrancaFalhou` (Billing) | OS volta ao status anterior; Supplies desfaz a baixa; Execution reabre o reparo |
| 5. Pagamento e entrega | `PagamentoConfirmado` (Billing) | `PagamentoEstornado` | OS bloqueia a entrega |
| Cancelamento da OS | `OSCancelada` (OS) | etapa terminal | Supplies libera e devolve peças; Billing cancela a cobrança ou estorna; Execution encerra |

**O que este serviço compensa:** **nada**. O Registry não participa da Saga: fornece dados de referência por REST e não muda estado em resposta a eventos.

## Executar localmente

Pré-requisitos: Java 17, Docker e Node.js (para os tokens de teste).

```bash
export $(node scripts/gerar-jwt-teste.mjs)    # REGISTRY_JWT_PUBLIC_KEY, JWT_TESTE, JWT_SERVICO, JWT_AUTH
docker compose up -d --build                  # API 8081, PostgreSQL 5433
```

Modo dev: `docker compose up -d registry-db` e `./mvnw quarkus:dev -pl registry-rest -am`. As migrations criam dados de demonstração fictícios, inclusive o primeiro administrador (ver [UsuarioEquipeResource](docs/resources/UsuarioEquipeResource.md)). Mais em [docs/06-operacao-local.md](docs/06-operacao-local.md).

## API

Prefixo `/api/v4`. Exige JWT (`iss`/`aud` `mekano-api`, perfil em `groups`).

| Rotas | Perfis |
|---|---|
| `/clientes`, `/veiculos` (escrita) | recepcionista, administrador (excluir e reativar: só administrador) |
| `PATCH /clientes/{uuid}/documento`, `POST /usuarios-equipe` | administrador |
| `/pecas`, `/servicos` | leitura para a equipe e `service:os`; escrita restrita |
| `POST /internal/pecas/batch` | `service:supplies-purchase` |
| `POST /internal/auth/**` | `service:auth`; o Ingress bloqueia `/api/registry/internal` |

Swagger UI em `http://localhost:8081/q/swagger-ui` e OpenAPI em `/q/openapi`, **habilitados em todos os perfis**.

No cluster, o Ingress só publica a API (não publica `/q`), então use port-forward:

```bash
kubectl -n mekano port-forward svc/mekano-registry-service 9080:80
# http://localhost:9080/q/swagger-ui
```

Coleção Postman: [Mekano-Registry](docs/postman/Mekano-Registry.postman_collection.json) (variáveis `baseUrl`, `token`, `serviceToken`, `authToken`). Contratos: [docs/04-contratos-api.md](docs/04-contratos-api.md) e [docs/resources](docs/resources).

## Testes e cobertura

```bash
./mvnw -B verify   # testes com H2, sem Docker
```

Relatório agregado: `registry-coverage/target/site/jacoco/index.html`. O build falha abaixo de **80%** de instruções e linhas (RN-052).

**Evidência medida com JaCoCo em 23/12/2026** (`verify` local com sucesso: 232 testes, 0 falhas, 0 erros, 0 ignorados):

| Escopo | Linhas | Instruções | Ramos |
|---|---|---|---|
| Agregado | **93,3%** (1411/1513) | 92,7% | 69,5% |

SonarCloud: [FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API](https://sonarcloud.io/summary/overall?id=FIAP-SOFTWARE-ARCHITECTURE-TEAM_Mekano-Registry-Service-API). O plano Free só analisa a branch principal e os PRs voltados para ela, então os badges refletem essa branch e podem não incluir o que ainda está em PR.

## CI/CD e deploy

- **CI** ([ci.yml](.github/workflows/ci.yml)), em push (`main`, `feature/**`, `test/**`) e PR para `main`: `verify`, Compose, Newman e SonarCloud.
- **CD** ([cd.yml](.github/workflows/cd.yml)), em push na `main` ou manual: imagem no GHCR, `terraform/app` e deploy no EKS `mekano-eks`, namespace `mekano`. Cria também o NLB interno `mekano-registry-internal` e mostra no resumo o valor de `REGISTRY_API_URL` a cadastrar no Serverless.
- Antes: rede e cluster (repositório da OS), banco ([infra-database.yml](.github/workflows/infra-database.yml)), chave pública do JWT no Secrets Manager (Serverless), variáveis `AWS_ROLE_ARN`, `OS_API_URL` (no cluster, `http://mekano-os-service.mekano.svc.cluster.local/api/v1`) e `AUTH_API_URL`, secret `GHCR_PULL_TOKEN` e o segredo `mekano/<env>/auth/servico/registry` com valor no Secrets Manager (`<env>` = `vars.AUTH_ENVIRONMENT`, padrão `dev`). O preflight aborta se faltar algum.

> **Estado do deploy:** os workflows, o Terraform e os manifestos existem no repositório, mas o deploy da fase 4 **ainda não foi executado nem validado na AWS** (22/12/2026).

## Observabilidade

- Métricas Prometheus em `/q/metrics`; os pods têm as anotações `prometheus.io/*`.
- Logs em JSON no perfil `prod`, com `X-Correlation-Id` (recebido ou gerado) e `traceId`.
- Traces OpenTelemetry por OTLP (`OTEL_EXPORTER_OTLP_ENDPOINT`, desligue com `OTEL_SDK_DISABLED=true`); o contexto segue nas mensagens pelo atributo `traceparent`.
- Painéis, alertas e a pilha (Prometheus, Grafana, Loki, Tempo, Alloy) ficam em [Mekano-infrastructure-Observability](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-infrastructure-Observability).

## Documentação

Índice em [docs/README.md](docs/README.md): [arquitetura](docs/01-arquitetura.md), [modelo de dados](docs/03-modelo-de-dados.md), [ADRs](docs/adr).

## Repositórios do produto

- [OS (ordem de serviço, rede e cluster)](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-OS-Service-API)
- [Billing (orçamento e pagamento)](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-Billing-Service-API)
- [Supplies (estoque e compras)](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-Supplies-Purchase-Request-Service-API)
- [Execution (fila e produção)](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-Execution-Service-API)
- [Serverless (login)](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-Serverless)
- [Observabilidade](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-infrastructure-Observability)
- [Documentação do produto](https://github.com/FIAP-SOFTWARE-ARCHITECTURE-TEAM/Mekano-DOCS)
