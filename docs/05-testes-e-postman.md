# Testes e Postman — Mekano Registry Service API

**Branch final:** `test/sprint-5-testes-e-postman`
**Base URL:** `http://localhost:8081/api/v4`

---

## 1. Estratégia

A implementação (Sprints 0–5) está concluída com build verde. A **migração completa** dos testes existentes do monólito e a **organização dos JSONs do Postman** foram feitas na branch final `test/sprint-5-testes-e-postman` (PR #6, mergeado).

Tipos de teste:

| Tipo | Ferramenta | O que cobre |
|---|---|---|
| Unitário de domínio | JUnit 5 + AssertJ | Entidades, VOs, regras |
| Unitário de application | JUnit 5 + Mockito | Services, validações, ports |
| Integração | QuarkusTest + H2 em memória (`MODE=PostgreSQL`) | Repositórios, seed e mappers |
| Migrations | PostgreSQL 16 via Docker Compose + Flyway | V1–V5 e seed aplicados no banco real |
| REST | QuarkusTest + RestAssured | Resources, DTOs, status, Problem Details |
| Contrato | WireMock | Cliente do batch consumido pelo Supplies |
| E2E | Postman/Newman | Fluxo com os dois serviços |

---

## 2. Migração dos testes do monólito

Origem: `../Mekano-API/*/src/test`. A migração foi feita por **paridade de comportamento no escopo Registry** (não cópia literal), preservando `/api/v4`, `com.fiap.mekano.registry.*` e sem domínios fora do escopo.

### 2.1 Domínio (`mekano-domain/src/test`)

| Teste de origem | Destino no Registry | Status | Observação |
|---|---|---|---|
| `ClienteTest` | `registry-domain` | ✅ Adaptado | Invariantes, CPF/email/telefone/endereço, reconstituição. |
| `VeiculoTest` | `registry-domain` | ✅ Adaptado | Placa normalizada, cliente, marca/modelo/ano, reconstituição. |
| `PecaTest` | `registry-domain` | ✅ Adaptado | **Somente catálogo**; sem saldo/reserva/estoque mínimo. |
| `ServicoTest` | `registry-domain` | ✅ Adaptado | Valor, descrição opcional, isActive/reconstituição. |
| `valueobject/*` | `registry-domain` | ✅ Já existente | CPF, Email, Telefone, Endereco, PlacaVeiculo. |
| `DomainRecordsTest` | `registry-domain` | ✅ Adicionado | Records/comandos do Registry (`Create/Update*Command`, `EnderecoCommand`). |

### 2.2 Application (`mekano-application/src/test`)

| Teste de origem | Destino no Registry | Status | Observação |
|---|---|---|---|
| `ClienteServiceTest` | `registry-application` | ✅ Adaptado | Criar/atualizar/buscar/desativar/reativar, 404/409, update de inativo. |
| `VeiculoServiceTest` | `registry-application` | ✅ Adaptado | Vincular cliente, placa duplicada, update de inativo, paginação/filtros. |
| `PecaServiceTest` | `registry-application` | ✅ Adaptado | Catálogo, sem movimentação de estoque. |
| `ServicoServiceTest` | `registry-application` | ✅ Adaptado | CRUD, nome duplicado, reativação em conflito. |
| `event/*` relacionado a cadastro | N/A | ⚪ Não aplicável | Registry atual não publica eventos de cadastro. |

### 2.3 Infrastructure (`mekano-infrastructure/src/test`)

| Teste de origem | Destino no Registry | Status | Observação |
|---|---|---|---|
| `ClienteRepositoryImplTest` | `registry-infrastructure` | ✅ Já existente | `@QuarkusTest` + H2 `MODE=PostgreSQL`. |
| `VeiculoRepositoryImplTest` | `registry-infrastructure` | ✅ Já existente | FK cliente, filtro por cliente/placa. |
| `PecaRepositoryImplTest` | `registry-infrastructure` | ✅ Já existente | Catálogo; sem saldo/estoque mínimo; batch/findAll. |
| `ServicoRepositoryImplTest` | `registry-infrastructure` | ✅ Já existente | CRUD, nome duplicado, reativação. |
| `EnderecoMapperTest` | N/A | ⚪ Não aplicável | Registry não possui `EnderecoMapper` dedicado; mapeamento coberto por entity/DTO mappers e testes de persistência/REST. |
| `audit/AuditoriaListener*` | N/A | ⚠️ Gap documentado | Registry não possui infraestrutura de auditoria (`AuditoriaListener/Origem/Context/audit fields`). Sem migração sem infra equivalente. |

### 2.4 REST (`mekano-rest/src/test`)

| Teste de origem | Destino no Registry | Status | Observação |
|---|---|---|---|
| `ClienteResourceTest` | `registry-rest` | ✅ Já existente | `/api/v4/clientes`, CRUD, filtros, Problem Details. |
| `VeiculoResourceTest` | `registry-rest` | ✅ Já existente | `/api/v4/veiculos`, CRUD, validações, 404/409. |
| `VeiculoGetResourceTest` | `registry-rest` | ✅ Coberto | Cobertura equivalente em `VeiculoResourceTest` (GET ativo/inexistente/inativo após delete). |
| `PecaResourceTest` | `registry-rest` | ✅ Já existente | `/api/v4/pecas`; **sem estoque**. |
| `ServicoResourceTest` | `registry-rest` | ✅ Já existente | `/api/v4/servicos`. |
| `FaultToleranceTest` (partes aplicáveis) | N/A | ⚠️ Gap documentado | Registry atual não declara anotações/políticas Fault Tolerance equivalentes nas operações Registry. |
| `AuditoriaAuditFieldsTest` | N/A | ⚠️ Gap documentado | Sem campos/infra de auditoria expostos no Registry. |

## 3. Novos testes obrigatórios

| Teste | Responsabilidade | Status |
|---|---|---|
| `PecaBatchResourceTest` | Endpoint interno retorna encontradas/não encontradas/validações | ✅ Existente |
| `PecaBatchContractTest` | Contrato consumido pelo Supplies | ✅ Coberto por `PecaBatchResourceTest` + `scripts/Test-RegistrySuppliesE2E.ps1` (contrato externo no repo Supplies) |
| `SeedDataMigrationTest` | UUIDs fixos e idempotência | ✅ Existente |
| `OpenApiCatalogTest` | `/api/v4` e schemas corretos | ✅ Coberto por `ObservabilityTest` (`/q/openapi` contém `/api/v4`) |

## 4. Postman

Arquivos:

- `docs/postman/Mekano-Registry.postman_collection.json`
- `docs/postman/Mekano-Registry-Local.postman_environment.json`

Estado Sprint 5:

- `baseUrl=http://localhost:8081/api/v4`.
- Variáveis/UUIDs do seed: `clienteUuid`, `veiculoUuid`, `servico1Uuid`, `servico2Uuid`, `peca1Uuid`, `peca2Uuid`.
- Pastas: Clientes, Veículos, Peças Catálogo, Serviços, Interno (Batch). Health/Metrics permanecem em endpoints Quarkus fora da coleção de negócio.
- Cenários CRUD básicos com testes de status e captura de UUID criado; batch inclui contrato `pecas/naoEncontradas`.
- **Validação executada em 2026-11-29:** coleção executada com Newman contra a instância Docker ativa (Registry + PostgreSQL com seed) — 27 requisições, 33 asserções, **0 falhas**. A primeira rodada encontrou um nome de serviço residual de execução anterior; após remover esse registro de teste, a coleção passou integralmente.

## 5. CI e cobertura

CI (`.github/workflows/ci.yml`) executa em `push` nas branches `main`, `start`, `feature/**` e `test/**`, e em PR para `main`:

1. Build/teste Java: `./mvnw -B verify`.
2. Sobe PostgreSQL + Registry com `docker compose up -d --build --wait` (aguarda o healthcheck).
3. Executa a coleção marcada como `v4.0.0`:

```bash
newman run docs/postman/Mekano-Registry.postman_collection.json \
  -e docs/postman/Mekano-Registry-Local.postman_environment.json \
  --env-var "baseUrl=http://localhost:8081/api/v4" \
  --env-var "apiVersion=v4.0.0" \
  --reporters cli,junit \
  --reporter-junit-export newman/report.xml
```

4. Publica `newman/report.xml`, mostra logs em caso de falha e derruba os containers com `docker compose down -v`.
5. PRs de forks e dependabot pulam apenas o passo Newman; o build Java continua obrigatório.

Cobertura:

- JaCoCo configurado no parent POM (`prepare-agent` + `report`).
- Workflow publica `**/target/site/jacoco/**`.
- Sem `jacoco:check` com threshold rígido neste sprint; meta sugerida permanece 80% em domain/application.

## 6. Critérios de conclusão

- [x] Testes do escopo Registry migrados/adaptados por paridade de comportamento.
- [x] Nenhum teste de domínio fora do escopo adicionado.
- [x] Postman/ambiente atualizados para `/api/v4` e seeds fixos.
- [x] Suíte completa `./mvnw -B verify` executada e verde em 2026-11-29 (121 testes: 52 domínio, 27 application, 12 infrastructure, 30 REST).
- [x] Postman/Newman validado contra instância ativa com seed (27 requisições, 33 asserções, 0 falhas).
- [x] Gaps não aplicáveis documentados (auditoria, fault tolerance, mapper auditoria).

## 7. Status Sprint 5 (execução)

**Data:** 2026-11-28 (migração) · 2026-11-29 (validação final)  
**Branch:** `test/sprint-5-testes-e-postman`

### Executado

- Adicionado `DomainRecordsTest` no `registry-domain`.
- Ampliados testes de domínio/aplicação: `ClienteTest`, `VeiculoTest`, `ServicoTest`, `ClienteServiceTest`, `VeiculoServiceTest` (casos de invalidação, reconstituição, update de inativo).
- Postman collection expandida para CRUD de clientes/veículos/peças/serviços + batch interno, mantendo seed UUIDs e `baseUrl` `/api/v4`.
- README/docs atualizados para refletir estado Sprint 5 e gaps.

### Verificação

- ✅ `./mvnw -pl registry-domain,registry-application -DskipITs "-Dsurefire.failIfNoSpecifiedTests=false" "-Dtest=DomainRecordsTest,ClienteTest,VeiculoTest,PecaTest,ServicoTest,*ServiceTest" test` — **BUILD SUCCESS** (Domain 29/0/0, Application 27/0/0).
- ✅ `./mvnw -B verify` completo em 2026-11-29 — **BUILD SUCCESS** em 2:01 min; 121 testes, 0 falhas/erros (Domain 52, Application 27, Infrastructure 12, REST 30). Reator completo (`registry-domain` → `registry-rest`) verde.
- ✅ Newman com `docs/postman/Mekano-Registry.postman_collection.json` + ambiente local em 2026-11-29 — **27 requisições, 33 asserções, 0 falhas**, contra a API Docker em `localhost:8081/api/v4` e PostgreSQL com seed.
- ✅ Flyway no banco real: `V1`–`V5` com `success = t`, confirmado em `flyway_schema_history`.

> **Limite dos testes automatizados:** `registry-*/src/test/resources/application.properties` usa H2 em memória com `MODE=PostgreSQL`, `devservices.enabled=false`, `flyway.migrate-at-start=false` e `hibernate-orm.schema-management.strategy=drop-and-create`. Ou seja, as migrations **não** são executadas pela suíte — o schema é gerado pelas entidades. A validação real das migrations é feita no PostgreSQL/Docker (Flyway + Newman), como acima. `SeedDataMigrationTest` aplica `V5__seed_dados_iniciais.sql` manualmente para checar UUIDs fixos e idempotência.

### Gaps / decisões

- **Auditoria/Fault Tolerance:** testes do monólito não migrados porque o Registry não possui infraestrutura/anotações equivalentes; manter documentado, não criar teste fake.
- **Peça estoque:** qualquer teste de saldo/reserva/estoque mínimo do monólito foi excluído; Registry cobre apenas catálogo.
- **Contrato batch com Supplies:** cobertura local via `PecaBatchResourceTest`; contrato ponta-a-ponta coberto no repo Supplies/E2E isolado.
