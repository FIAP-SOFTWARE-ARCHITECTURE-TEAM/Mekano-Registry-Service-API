# Mekano Registry Service API

API de cadastro e catálogo do projeto **Mekano** — **Fase 4**.

> **Status atual:** Implementação dos Sprints 0–5 concluída — CRUDs, catálogo, batch, seed, OpenAPI, hardening, integração E2E com o Supplies, testes e Postman. PRs #1–#6 mergeados; tag local `v4.0.0` criada (push da tag não executado).

> **Prefixo de todos os endpoints:** `/api/v4`
>
> Exemplo: `GET http://localhost:8081/api/v4/clientes`

### Status dos sprints

| Sprint | Escopo | Status |
|---|---|---|
| 0 | Fundação: POMs, compose, Dockerfile, CI e ADRs | ✅ Implementado |
| 1 | Clientes e veículos | ✅ Implementado |
| 2 | Peças, serviços e batch interno | ✅ Implementado |
| 3 | Seed, OpenAPI, Postman base e documentação | ✅ Implementado |
| 4 | Integração e hardening | ✅ Implementado e mergeado (PR #5); tag local `v4.0.0` criada |
| 5 | Testes e Postman | ✅ Implementado e mergeado (PR #6); detalhes em `docs/05-testes-e-postman.md` |

---

## 1. O que este serviço faz

O Registry é o serviço de **dados mestres e catálogo** do Mekano. Ele é responsável por:

- CRUD de **clientes**;
- CRUD de **veículos**;
- CRUD de **peças/insumos** (somente catálogo: código, descrição e valor);
- CRUD de **serviços**;
- Endpoint interno de **consulta em lote de peças** para o serviço de Supplies.

## 2. O que este serviço NÃO faz

- **Estoque** (saldo atual, saldo reservado, estoque mínimo e movimentos) — pertence ao `Mekano-Supplies-Purchase-Request-Service-API`;
- Requisição de compra;
- NF de entrada;
- Ordens de serviço, orçamentos, pagamentos, WhatsApp e autenticação.

A separação é intencional: o Registry é **catálogo**; o Supplies é **estoque + compras + NF**.
A decisão está registrada em [`docs/adr/ADR-003-catalogo-de-pecas.md`](docs/adr/ADR-003-catalogo-de-pecas.md).

---

## 3. Stack

| Item | Versão/uso |
|---|---|
| Java | 17 |
| Quarkus | 3.36.0 |
| Maven | Multi-módulo (wrapper) |
| PostgreSQL | 16 |
| Flyway | Migrations |
| Hibernate ORM / Panache | Persistência |
| MapStruct | Mapeamento |
| Lombok | Redução de boilerplate |
| SmallRye OpenAPI | Swagger/OpenAPI |
| JUnit 5 / AssertJ / Mockito / RestAssured | Testes |

## 4. Arquitetura

Clean Architecture, com os mesmos padrões do monólito Mekano:

```text
registry-rest            (Quarkus app / resources / DTOs)
  ├── registry-application (services / use cases)
  ├── registry-infrastructure (JPA / repos / mappers / migrations)
  └── registry-domain (models / VOs / ports / exceptions)
```

- Pacotes base: `com.fiap.mekano.registry.*`
- Prefixo REST: `quarkus.rest.path=/api/v4`
- Banco: `mekano_registry`
- Porta da API: `8081`
- Porta do PostgreSQL: `5433`

Detalhes em [`docs/01-arquitetura.md`](docs/01-arquitetura.md).

---

## 5. Como rodar localmente

### 5.1 Pré-requisitos

- Java 17
- Docker Desktop
- Maven Wrapper (`./mvnw` / `mvnw.cmd`)

### 5.2 Subir banco + API com Docker Compose

```bash
docker compose up -d --build
```

A API ficará disponível em:

- API: `http://localhost:8081/api/v4`
- Swagger UI: `http://localhost:8081/q/swagger-ui`
- Health: `http://localhost:8081/q/health`
- Métricas: `http://localhost:8081/q/metrics`

### 5.3 Rodar em modo dev (Maven)

```bash
docker compose up -d registry-db
./mvnw quarkus:dev -pl registry-rest -am
```

No Windows:

```powershell
docker compose up -d registry-db
.\mvnw.cmd quarkus:dev -pl registry-rest -am
```

### 5.4 Resetar banco e reaplicar migrations/seed

```bash
docker compose down -v
docker compose up -d --build
```

> As migrations são **finais** (sem migrations de correção). Durante a fase acadêmica, alterações de schema devem ser feitas na migration original e o volume recriado.

---

## 6. Banco de dados e DBeaver

Após subir os containers:

| Configuração | Valor |
|---|---|
| Driver | PostgreSQL |
| Host | `localhost` |
| Porta | `5433` |
| Database | `mekano_registry` |
| Usuário | `mekano` |
| Senha | `mekano` |

Passo a passo no DBeaver:

1. **Database → New Database Connection → PostgreSQL**.
2. Preencha host, porta, database, usuário e senha conforme a tabela.
3. Teste a conexão e finalize.
4. As tabelas estarão no schema `public`.

Detalhes em [`docs/06-operacao-local.md`](docs/06-operacao-local.md).

---

## 7. Seed inicial

A migration `V5__seed_dados_iniciais.sql` cria dados de demonstração com UUIDs fixos:

| Entidade | UUID |
|---|---|
| Cliente | `11111111-1111-1111-1111-111111111111` |
| Veículo | `22222222-2222-2222-2222-222222222222` |
| Serviço — Troca de Óleo | `33333333-3333-3333-3333-333333333333` |
| Serviço — Alinhamento e Balanceamento | `44444444-4444-4444-4444-444444444444` |
| Peça — `PEA-001` | `55555555-5555-5555-5555-555555555555` |
| Peça — `PEA-002` | `66666666-6666-6666-6666-666666666666` |

> O seed do Registry cria apenas o **catálogo** das peças. O estoque inicial das mesmas peças é criado pelo seed do Supplies (`V6__seed_estoque_inicial.sql`).

---

## 8. Endpoints

### 8.1 Públicos

| Método | Endpoint | Descrição |
|---|---|---|
| POST/GET/PUT/DELETE/PATCH | `/api/v4/clientes` | CRUD de clientes; `PATCH /{uuid}/reativar` |
| POST/GET/PUT/DELETE/PATCH | `/api/v4/veiculos` | CRUD de veículos; `PATCH /{uuid}/reativar` |
| POST/GET/PUT/DELETE/PATCH | `/api/v4/pecas` | CRUD de peças (catálogo) |
| POST/GET/PUT/DELETE/PATCH | `/api/v4/servicos` | CRUD de serviços |

Filtros e paginação dos endpoints implementados:

- `GET /api/v4/clientes?page=0&size=20&nome=Cliente&isActive=true`
- `GET /api/v4/veiculos?page=0&size=20&clienteUuid=...&placa=ABC1D23&isActive=true`
- `GET /api/v4/pecas?page=0&size=20&codigo=PEA&descricao=Filtro&isActive=true`
- `GET /api/v4/servicos?page=0&size=20&nome=Troca&isActive=true`
- `page` default `0`, `size` default `20` (máximo `100`), resposta com `content`, `page`, `size`, `totalElements` e `totalPages`.
- Erros no padrão RFC 7807 (`application/problem+json`).

### 8.2 Interno

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/api/v4/internal/pecas/batch` | Consulta em lote de peças para o Supplies |
| POST | `/api/v4/internal/auth/clientes/consulta` | Cliente por CPF para a função de login (`service:auth`) |
| POST | `/api/v4/internal/auth/equipe/verificacao` | Conferência de usuário e senha da equipe (`service:auth`) |

Contratos completos em [`docs/04-contratos-api.md`](docs/04-contratos-api.md). Guias detalhados por resource (endpoints, DTOs, diagramas Mermaid, regras e consumidores):

| Guia | Resource |
|---|---|
| [`docs/resources/ClienteResource.md`](docs/resources/ClienteResource.md) | `/clientes` — RF01, CPF imutável e soft delete |
| [`docs/resources/VeiculoResource.md`](docs/resources/VeiculoResource.md) | `/veiculos` — RF02, placa única e vínculo com cliente ativo |
| [`docs/resources/PecaResource.md`](docs/resources/PecaResource.md) | `/pecas` — RF12 somente catálogo, sem estoque |
| [`docs/resources/ServicoResource.md`](docs/resources/ServicoResource.md) | `/servicos` — RF03, catálogo de preços |
| [`docs/resources/PecaBatchResource.md`](docs/resources/PecaBatchResource.md) | `/internal/pecas/batch` — único contrato interno com o Supplies |

O batch recebe de 1 a 100 UUIDs e retorna `pecas` e `naoEncontradas`; peças inativas são incluídas com `isActive=false`.
OpenAPI: `http://localhost:8081/q/openapi`; Swagger UI: `http://localhost:8081/q/swagger-ui`.

---

## 9. Autenticação e perfis (RN-046-4)

Todos os endpoints de negócio exigem JWT (Ed25519, `iss`/`aud` = `mekano-api`, perfil em `groups`), validado com a chave **pública** informada em `REGISTRY_JWT_PUBLIC_KEY` (PEM). Sem token ou token inválido: `401`; perfil não permitido: `403`. `/q/health`, `/q/metrics`, `/q/openapi` e `/q/swagger-ui` ficam abertos.

| Endpoint | Perfis |
|---|---|
| `POST`/`PUT` clientes e veículos | `recepcionista`, `administrador` |
| `GET` clientes e veículos | `recepcionista`, `administrador`, `service:os`, `service:billing` |
| `DELETE` e `PATCH .../reativar` de clientes e veículos | `administrador` |
| `PATCH /clientes/{uuid}/documento`, `POST /usuarios-equipe` | só `administrador` |
| Peças, escrita | `almoxarife`, `administrador` |
| Peças, leitura | `recepcionista`, `mecanico`, `almoxarife`, `administrador`, `service:os` |
| Serviços, escrita | `administrador` |
| Serviços, leitura | `recepcionista`, `mecanico`, `administrador`, `service:os` |
| `POST /internal/pecas/batch` | `service:supplies-purchase` |
| `POST /internal/auth/**` | só `service:auth` (ver [`AuthInternalResource.md`](docs/resources/AuthInternalResource.md)) |

**Comportamento do JWT (global):** a extensão valida o `Authorization: Bearer` de **toda** requisição que o traz, inclusive em rota sem perfil exigido: um Bearer inválido em `/q/health` ou `/q/openapi` responde `401`; sem o cabeçalho, essas rotas respondem normalmente. Sem `REGISTRY_JWT_PUBLIC_KEY` a aplicação **sobe** (a chave tem valor padrão vazio), nenhum token é aceito, rotas abertas continuam respondendo e as protegidas respondem `401`. Cobertos em `JwtGlobalBehaviorTest` e `JwtSemChavePublicaTest`.

Matriz de origem: `specs/SECURITY.md` §2.2 (Mekano). Notas por resource em [`docs/resources/`](docs/resources/).

---|---|
| Clientes/veículos (leitura/escrita) | `admin`, `atendente` |
| Clientes/veículos (exclusão/reativação) | `admin` |
| Peças/serviços | `admin` |
| Batch interno de peças | `service:supplies-purchase` |

Detalhes em [`docs/07-decisoes-e-riscos.md`](docs/07-decisoes-e-riscos.md).

---

## 10. Testes e Postman

```bash
./mvnw -B verify          # build completo + testes + JaCoCo
./mvnw test -pl registry-domain      # VOs, entidades e comandos
./mvnw test -pl registry-application # services com Mockito
./mvnw test -pl registry-infrastructure # repositorios/mappers/seed com H2
./mvnw test -pl registry-rest        # REST Assured + health/OpenAPI
```

- Suíte atual cobre domínio, aplicação, infraestrutura e REST no escopo Registry (`/api/v4`), incluindo CRUD, filtros/paginação, soft delete/reativação, batch interno e seed.
- Integração e REST usam H2 em memória (`MODE=PostgreSQL`) para não depender de Docker no build; as migrations são exercitadas no PostgreSQL/Docker e pela suíte funcional.
- CI executa `./mvnw -B verify`, sobe o compose e roda Newman na coleção `v4.0.0`, publicando `**/target/site/jacoco/**` e `newman/report.xml`.
- Coleção Postman: [`docs/postman/Mekano-Registry.postman_collection.json`](docs/postman/Mekano-Registry.postman_collection.json) (`v4.0.0`).
- Environment: [`docs/postman/Mekano-Registry-Local.postman_environment.json`](docs/postman/Mekano-Registry-Local.postman_environment.json) (inclui `apiVersion=v4.0.0`).

```bash
newman run docs/postman/Mekano-Registry.postman_collection.json \
  -e docs/postman/Mekano-Registry-Local.postman_environment.json \
  --reporters cli
```

- A migração do monólito foi feita por **paridade de comportamento no escopo Registry**: testes fora de escopo (OS/orçamento/pagamento/NF/estoque/auth/auditoria/FaultTolerance) não foram copiados; gaps e mapeamentos estão em [`docs/05-testes-e-postman.md`](docs/05-testes-e-postman.md).

### E2E Registry + Supplies

O Compose isolado e o teste de integração ficam em [`docker-compose.e2e.yml`](docker-compose.e2e.yml) e [`scripts/Test-RegistrySuppliesE2E.ps1`](scripts/Test-RegistrySuppliesE2E.ps1). Instruções para subir, testar e remover o ambiente estão em [`docs/06-operacao-local.md`](docs/06-operacao-local.md).

---

## 11. Branches e fluxo de entrega

| Branch | Sprint | Objetivo |
|---|---|---|
| `start` | Sprint 0 | Estrutura inicial, docs, README, `.gitignore`, POM, compose e CI |
| `feature/sprint-1-clientes-veiculos` | Sprint 1 | Clientes e veículos |
| `feature/sprint-2-pecas-servicos-batch` | Sprint 2 | Peças, serviços e batch interno |
| `feature/sprint-3-seed-docs-openapi` | Sprint 3 | Seed, OpenAPI, Postman e docs |
| `feature/sprint-4-integracao-entrega` | Sprint 4 | Integração, hardening e release |
| `test/sprint-5-testes-e-postman` | Sprint 5 | Migração/organização dos testes e Postman |

Regras:

- **Nunca** push direto em `main`.
- Cada sprint = uma branch + PR para `main`.
- Exceção única: commit inicial vazio em `main` para viabilizar o primeiro PR.
- Merge somente com CI verde.

Plano detalhado em [`docs/02-plano-de-tarefas.md`](docs/02-plano-de-tarefas.md).

---

## 12. Documentação

| Documento | Conteúdo |
|---|---|
| [`docs/00-escopo.md`](docs/00-escopo.md) | Escopo e limites do serviço |
| [`docs/01-arquitetura.md`](docs/01-arquitetura.md) | Clean Architecture, módulos e dependências |
| [`docs/02-plano-de-tarefas.md`](docs/02-plano-de-tarefas.md) | Sprints, branches, tarefas e critérios de aceite |
| [`docs/03-modelo-de-dados.md`](docs/03-modelo-de-dados.md) | Tabelas, migrations e seed |
| [`docs/04-contratos-api.md`](docs/04-contratos-api.md) | Endpoints públicos e internos |
| [`docs/05-testes-e-postman.md`](docs/05-testes-e-postman.md) | Migração de testes e Postman |
| [`docs/06-operacao-local.md`](docs/06-operacao-local.md) | Docker, DBeaver, variáveis e troubleshooting |
| [`docs/07-decisoes-e-riscos.md`](docs/07-decisoes-e-riscos.md) | ADRs, decisões e riscos |
| [`docs/resources/ClienteResource.md`](docs/resources/ClienteResource.md) | Guia do resource de clientes |
| [`docs/resources/VeiculoResource.md`](docs/resources/VeiculoResource.md) | Guia do resource de veículos |
| [`docs/resources/PecaResource.md`](docs/resources/PecaResource.md) | Guia do catálogo de peças (sem estoque) |
| [`docs/resources/ServicoResource.md`](docs/resources/ServicoResource.md) | Guia do catálogo de serviços |
| [`docs/resources/PecaBatchResource.md`](docs/resources/PecaBatchResource.md) | Guia do batch interno consumido pelo Supplies |
| [`docs/adr/ADR-001-stack.md`](docs/adr/ADR-001-stack.md) | Stack Java 17 + Quarkus + Maven multi-módulo |
| [`docs/adr/ADR-002-postgresql.md`](docs/adr/ADR-002-postgresql.md) | PostgreSQL 16 + Flyway |
| [`docs/adr/ADR-003-catalogo-de-pecas.md`](docs/adr/ADR-003-catalogo-de-pecas.md) | Catálogo no Registry × estoque no Supplies |
| [`docs/adr/ADR-004-comunicacao-rest.md`](docs/adr/ADR-004-comunicacao-rest.md) | REST/JSON, RFC 7807 e paginação |
| [`docs/adr/ADR-005-migrations-finais.md`](docs/adr/ADR-005-migrations-finais.md) | Migrations finais e seed |

---

## 13. Licença

Projeto acadêmico — FIAP. Uso educacional.

## Deploy (AWS / EKS)

O workflow `.github/workflows/cd.yml` roda em push na `main` e por `workflow_dispatch`: testes, imagem no GHCR, `terraform/app` e deploy no cluster `mekano-eks` (namespace `mekano`). Ele não destrói nada e para com mensagem clara se faltar pré-requisito.

Antes do primeiro deploy:

- Stacks da infra compartilhada, do OS (`terraform/app`, que cria `os-events.fifo` e `os-inbound.fifo`) e do Mekano-Serverless aplicados.
- Workflow `Infra Database (Terraform)` aplicado (segredo `mekano/prod/mekano-registry-service/db`). O Flyway migra o banco na subida da aplicação.
- Valores gravados no Secrets Manager: `mekano/dev/auth/jwt-public-key`.
- GitHub: variable `AWS_ROLE_ARN` e secret `GHCR_PULL_TOKEN` (PAT classic com `read:packages`). O Registry não chama outros serviços.

**Função de login (ADR-025):** o deploy cria o NLB interno `mekano-registry-internal` e mostra no resumo do workflow o valor `REGISTRY_API_URL=http://<hostname>/api/v4`, que deve ser cadastrado como variável no GitHub do Mekano-Serverless. O Ingress responde 403 em `/api/registry/internal`.
