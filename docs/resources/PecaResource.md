# PecaResource — catálogo de peças/insumos

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/PecaResource.java`
**Base:** `http://localhost:8081/api/v4` · **Path do resource:** `/pecas`
**Porta de entrada:** `PecaServicePort` → `PecaService`
**Tabela:** `pecas` (banco `mekano_registry`) — **sem colunas de estoque**

---

## 1. Finalidade

Este resource mantém apenas a **identidade e o preço de catálogo** da peça: `codigo`, `descricao`, `valorUnitario`, `isActive`. Saldo atual, saldo reservado, estoque mínimo e movimentos pertencem ao `Mekano-Supplies-Purchase-Request-Service-API` (ADR-003).

> **Esse resource existe pois** o RF12 do monólito (`Gerenciar Peças e Insumos`) exigia código, descrição e valor, mas o monólito mantinha `saldoAtual`/`saldoReservado` dentro da própria entidade `Peca`. Na Fase 4 esse campo foi extraído: o Registry guarda o que a peça **é** e o Supplies guarda **quantas existem**. A RF13 (reservar ao aprovar orçamento) e a RF16 (retirar peças na execução) consomem o `valorUnitario` daqui e o saldo de lá — nunca os dois no mesmo banco.

> **Autenticação (RN-046-4):** `@RolesAllowed` em todos os métodos. Perfis do JWT (claim `groups`); o `administrador` e listado explicitamente em cada operação (herda recepcionista, mecânico e almoxarife, RN-046). Sem token ou com token inválido: `401` (`application/problem+json`, ERR-070); perfil sem permissão: `403`. Matriz completa em `specs/SECURITY.md` §2.2. Escrita (`POST`, `PUT`, `DELETE`, `PATCH .../reativar`): `almoxarife`, `administrador`. Leitura (`GET`): `recepcionista`, `mecanico`, `almoxarife`, `administrador`, `service:os`.

---

## 2. Endpoints

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/pecas` | `201` + `Location` | `400`, `409` | Cadastra peça ativa no catálogo |
| `GET` | `/api/v4/pecas?page=0&size=20&sort=codigo,asc&codigo=PEA&descricao=Filtro&isActive=true` | `200` | — | Lista paginada e filtrada |
| `GET` | `/api/v4/pecas/{uuid}` | `200` | `404` | Busca por UUID (inclusive inativa) |
| `PUT` | `/api/v4/pecas/{uuid}` | `200` | `400`, `404`, `409` | Substitui código, descrição e valor |
| `DELETE` | `/api/v4/pecas/{uuid}` | `204` | `404` | Soft delete (`isActive=false`, `deletedAt`) |
| `PATCH` | `/api/v4/pecas/{uuid}/reativar` | `204` | `404`, `409` | Reativa; `409` se outro ativo usar o código |

Paginação: `page` default `0`, `size` default `20`, máximo `100` (acima limita; `size <= 0` → `20`).

Filtros: `codigo` e `descricao` (contém, case-insensitive), `isActive`. Ordenação aceita: `codigo`, `descricao`, `valorUnitario`, `createdAt`; campo inválido cai para `codigo`.

> **Não existe** endpoint de saldo, reserva, estoque mínimo ou movimento no Registry. Para isso, use `Mekano-Supplies-Purchase-Request-Service-API/docs/resources/EstoqueResource.md`.

---

## 3. DTOs de entrada

### `CreatePecaRequest` / `UpdatePecaRequest`

Campos idênticos nos dois DTOs (`PUT` é substituição completa):

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `codigo` | `String` | `@NotBlank`, `@Size(max=50)` | Único entre peças ativas; `strip()` aplicado |
| `descricao` | `String` | `@NotBlank`, `@Size(max=255)` | Obrigatória |
| `valorUnitario` | `BigDecimal` | `@NotNull`, `@DecimalMin("0.00")` exclusivo, `@Digits(10,2)` | Maior que zero |

```json
{
  "codigo": "PEA-001",
  "descricao": "Filtro de Óleo",
  "valorUnitario": 45.90
}
```

`PecaDtoMapper.toCommand()` → `CreatePecaCommand`/`UpdatePecaCommand`. `PecaService.create()` normaliza o código com `strip()`, chama `Peca.create()` (validação de domínio) e só então checa `existsByCodigo()`.

> O domínio também valida (`Peca.validar`): código/descrição em branco e valor `<= 0` viram `AppException(400)`. A validação Bean Validation e a validação de domínio são complementares.

---

## 4. DTOs de saída

### `PecaResponse`

`uuid`, `codigo`, `descricao`, `valorUnitario`, `isActive`, `createdAt`. **Nenhum campo de estoque.**

```json
{
  "uuid": "55555555-5555-5555-5555-555555555555",
  "codigo": "PEA-001",
  "descricao": "Filtro de Óleo",
  "valorUnitario": 45.90,
  "isActive": true,
  "createdAt": "2026-11-26T10:00:00"
}
```

### `PecaPageResponse`

`content: PecaResponse[]`, `page`, `size`, `totalElements`, `totalPages`.

### `PecaBatchItemResponse` (usado pelo endpoint interno)

`uuid`, `codigo`, `descricao`, `valorUnitario`, `isActive` — **sem `createdAt`**. Detalhes em `PecaBatchResource.md`.

---

## 5. Regras de domínio — por que cada uma existe

| Regra | Onde | Por que existe |
|---|---|---|
| Código único entre ativos | `existsByCodigo()` + índice parcial `ux_pecas_codigo_active` | O código é a chave de negócio usada em orçamentos e NFs; duplicidade geraria ambiguidade. |
| Código normalizado (`strip`) | `PecaService.normalize()` + `Peca.create()` | Evita `"PEA-001 "` e `"PEA-001"` serem tratados como peças diferentes. |
| Valor unitário > 0 | Bean Validation + `Peca.validar()` | RF12/RF06: o valor alimenta o cálculo do orçamento; valor zero geraria orçamento inválido. |
| Soft delete | `DELETE` → `isActive=false` | Histórico de NFs e orçamentos continua referenciando o UUID. |
| Reativação pode dar `409` | `existsByCodigoAndIdNot()` | Se outra peça ativa assumiu o código enquanto esta estava inativa, reativar geraria duplicidade. |
| Sem FK para o Supplies | `peca_uuid` é referência lógica lá | Bancos diferentes; o Supplies não acessa `mekano_registry` por FK. |

---

## 6. Fluxo interno

```mermaid
sequenceDiagram
    participant C as Administrador / Supplies (via batch)
    participant R as PecaResource
    participant M as PecaDtoMapper
    participant S as PecaService
    participant RP as PecaRepositoryImpl
    participant DB as mekano_registry

    C->>R: POST /pecas (CreatePecaRequest)
    R->>M: toCommand(request)
    R->>S: create(command) [@Transactional]
    S->>S: codigo = normalize + Peca.create (valida campos)
    S->>RP: existsByCodigo(codigo)
    alt Código já ativo
        S-->>R: AppException(409)
    else Livre
        S->>RP: create(peca) → INSERT
        R-->>C: 201 + Location + PecaResponse
    end
    Note over DB: tabela pecas NÃO tem saldo/reserva/mínimo
```

Leitura em lote (`/internal/pecas/batch`) usa o mesmo `PecaService.findByIds()` e o mesmo repositório — veja `PecaBatchResource.md`.

---

## 7. Erros

| Situação | Resposta |
|---|---|
| Código/descrição em branco, valor `<= 0`, mais de 10 inteiros ou 2 decimais | `400` |
| Código já cadastrado (criação/edição/reativação) | `409` (`peca.already.exists`) |
| UUID inexistente | `404` (`peca.not.found`) |
| Violação da constraint única no `INSERT`/`UPDATE` | convertida para `409` |

Erros seguem **RFC 7807** (`application/problem+json`). Não há `422` neste serviço.

---

## 8. Quem consome qual endpoint

| Consumidor | Cenário | Endpoint |
|---|---|---|
| Administrador | Manter catálogo de peças | `POST`, `GET`, `PUT`, `DELETE`, `PATCH /reativar` |
| Supplies (requisição de compra) | Validar UUIDs e buscar descrição/valor ao montar itens | `POST /api/v4/internal/pecas/batch` (`PecaBatchResource.md`) |
| Supplies (NF de entrada) | Enriquecer itens com descrição/valor do catálogo | `POST /internal/pecas/batch` |
| Futuro Orçamento | Calcular valor de itens de peça (RF06) | `GET /pecas/{uuid}` ou batch |
| Futuro Ordem de Serviço | Exibir descrição da peça consumida (RF16) | `GET /pecas/{uuid}` |

```text
POST /api/v4/internal/pecas/batch   → Supplies valida UUIDs e pega valorUnitario
POST /api/v4/internal/estoque/movimentos (Supplies) → reserva/consumo usa saldo, não catálogo
```

> Este resource **não** reserva, não credita e não debita estoque. Chamadas de `RESERVA`/`CONSUMO` devem ir para o Supplies.

---

## 9. Relação com o monólito `Mekano-API`

| Monólito | Registry (Fase 4) |
|---|---|
| RF12: `Peca` com código, descrição, valor **e saldo** | `Peca` com código, descrição e valor; saldo foi para o Supplies |
| `PecaRepositoryPort.creditarSaldo/debitarSaldo/reservarSaldo` | Não existe no Registry; virou `POST /internal/estoque/movimentos` no Supplies |
| RF06: orçamento usa peças + estoque disponível | Aqui está o `valorUnitario`; disponibilidade está no Supplies |
| EventStorming “Peças/Insumos disponíveis reservados” | Consome catálogo + estoque; só o catálogo fica aqui |
| `PecaService` publica evento de estoque mínimo | Registry não publica eventos; alerta de mínimo ficou no Supplies |

Os DTOs acima **não existem literalmente no monólito**; RFs e eventos de domínio são a fonte da justificativa.

---

## 10. Fontes

- `registry-rest/.../PecaResource.java`, `dto/CreatePecaRequest.java`, `dto/UpdatePecaRequest.java`, `dto/PecaResponse.java`, `dto/PecaPageResponse.java`, `mapper/PecaDtoMapper.java`
- `registry-application/.../PecaService.java`
- `registry-domain/.../Peca.java`
- `registry-infrastructure/.../PecaRepositoryImpl.java`, `db/migration/V3__create_pecas.sql`
- `docs/adr/ADR-003-catalogo-de-pecas.md`, `docs/04-contratos-api.md`, `resources/PecaBatchResource.md`
- `Mekano-API/docs/MEKANO_DOCUMENTATION.md` (RF06/RF12/RF13/RF16), `docs/EventStorming_Mermaid.md`, `mekano-application/.../peca/PecaService.java`
