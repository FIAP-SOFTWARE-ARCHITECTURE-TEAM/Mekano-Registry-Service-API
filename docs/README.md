# Documentação — Mekano Registry Service API

Índice da documentação do serviço de cadastro/catálogo do Mekano, **Fase 4**.

> **Prefixo dos endpoints:** `/api/v4`

## Navegação

| Documento | Conteúdo |
|---|---|
| [`00-escopo.md`](00-escopo.md) | Objetivo, escopo incluído, fora de escopo e critérios de aceite |
| [`01-arquitetura.md`](01-arquitetura.md) | Clean Architecture, módulos, dependências, portas e banco |
| [`02-plano-de-tarefas.md`](02-plano-de-tarefas.md) | Sprints, branches, tarefas, dependências e critérios de aceite |
| [`03-modelo-de-dados.md`](03-modelo-de-dados.md) | Tabelas, migrations finais, seed e regras de schema |
| [`04-contratos-api.md`](04-contratos-api.md) | Endpoints públicos e internos, exemplos e erros |
| [`05-testes-e-postman.md`](05-testes-e-postman.md) | Migração dos testes do monólito e dos JSONs do Postman |
| [`06-operacao-local.md`](06-operacao-local.md) | Docker Compose, DBeaver, variáveis e troubleshooting |
| [`07-decisoes-e-riscos.md`](07-decisoes-e-riscos.md) | Decisões, ADRs, roles futuras e riscos |
| [`resources/ClienteResource.md`](resources/ClienteResource.md) | Clientes: endpoints, DTOs, CPF imutável e quem consome a OS/orçamento |
| [`resources/VeiculoResource.md`](resources/VeiculoResource.md) | Veículos: placa antiga/Mercosul, vínculo com cliente ativo e imutabilidade |
| [`resources/PecaResource.md`](resources/PecaResource.md) | Peças: catálogo puro, sem saldo/reserva/mínimo (ADR-003) |
| [`resources/ServicoResource.md`](resources/ServicoResource.md) | Serviços: tabela de preços para OS/orçamento |
| [`resources/PecaBatchResource.md`](resources/PecaBatchResource.md) | Batch interno: contrato com o Supplies, `pecas` × `naoEncontradas` |
| [`adr/ADR-003-catalogo-de-pecas.md`](adr/ADR-003-catalogo-de-pecas.md) | Decisão: catálogo de peças no Registry, estoque no Supplies |

## Regras gerais

- **Fase 4** do projeto Mekano.
- **API prefix:** `/api/v4`.
- **Branches:** Sprints 0–5 entregues via PRs #1–#6, já mergeados em `main`.
- **Nunca** push direto em `main`; cada sprint usa uma branch e um PR.
- **Exceção única:** commit inicial vazio em `main` para viabilizar o primeiro PR.
- **Autenticação fora de escopo:** `@RolesAllowed` comentado com `TODO`.
- **Sem estoque neste serviço:** saldo, reservado e mínimo pertencem ao Supplies.
- **Migrations finais:** uma migration completa por tabela; sem migrations de correção nesta fase.
- **Testes e Postman:** migração/organização concluída na branch `test/sprint-5-testes-e-postman` (PR #6); detalhes e resultados da validação final em `05-testes-e-postman.md`.
