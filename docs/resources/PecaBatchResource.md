# PecaBatchResource — consulta interna de peças em lote

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/PecaBatchResource.java`
**Base:** `http://localhost:8081/api/v4` · **Path do resource:** `/internal/pecas`
**Endpoint único:** `POST /api/v4/internal/pecas/batch`
**Porta de entrada:** `PecaServicePort` → `PecaService` → `PecaRepositoryImpl.findByIds()`
**Tabela:** `pecas` (banco `mekano_registry`)

---

## 1. Finalidade

É o **único contrato interno do Registry** e o ponto de integração com o `Mekano-Supplies-Purchase-Request-Service-API`. Em uma única chamada, o Supplies envia os UUIDs das peças de uma requisição de compra / NF e recebe os dados de catálogo de cada uma, mais a lista de UUIDs que não existem.

> **Esse endpoint existe pois** o Supplies precisa validar e enriquecer os itens de uma requisição sem acessar o banco `mekano_registry` (banco próprio, sem FK cross-database — ADR-003). Fazer N chamadas a `GET /pecas/{uuid}` seria ineficiente; o batch resolve a validação em uma rodada. A RF14/RF15 do monólito (requisição e NF referenciando peças) é o consumo real desse contrato.

> **Autenticação (RN-046-4):** `@RolesAllowed("service:supplies-purchase")`. Só o token de serviço do Supplies (claim `groups` = `["service:supplies-purchase"]`) é aceito; sem token ou token inválido responde `401`, outro perfil (inclusive `administrador`) responde `403`.

---

## 2. Endpoint

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/internal/pecas/batch` | `200` | `400` | Classifica cada UUID em `pecas` ou `naoEncontradas` |

Não há paginação nem filtros: o limite é o próprio lote (máximo 100 UUIDs).

---

## 3. DTO de entrada

### `PecaBatchRequest`

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `pecaUuids` | `List<UUID>` | `@NotEmpty`, `@Size(max=100)`, elementos `@NotNull` | De 1 a 100 UUIDs |

```json
{
  "pecaUuids": [
    "55555555-5555-5555-5555-555555555555",
    "66666666-6666-6666-6666-666666666666",
    "99999999-9999-9999-9999-999999999999"
  ]
}
```

> UUIDs repetidos são **deduplicados** com `LinkedHashSet`, preservando a ordem da primeira ocorrência. O service recebe a lista já limpa.

---

## 4. DTO de saída

### `PecaBatchResponse`

| Campo | Tipo | Significado |
|---|---|---|
| `pecas` | `PecaBatchItemResponse[]` | Peças encontradas, na ordem da requisição |
| `naoEncontradas` | `UUID[]` | UUIDs sem correspondência, na ordem da requisição |

`PecaBatchItemResponse`: `uuid`, `codigo`, `descricao`, `valorUnitario`, `isActive` — **sem `createdAt`**, distinto de `PecaResponse`.

```json
{
  "pecas": [
    {
      "uuid": "55555555-5555-5555-5555-555555555555",
      "codigo": "PEA-001",
      "descricao": "Filtro de Óleo",
      "valorUnitario": 45.90,
      "isActive": true
    },
    {
      "uuid": "66666666-6666-6666-6666-666666666666",
      "codigo": "PEA-002",
      "descricao": "Pastilha de Freio",
      "valorUnitario": 120.00,
      "isActive": false
    }
  ],
  "naoEncontradas": ["99999999-9999-9999-9999-999999999999"]
}
```

> Todo UUID recebe **exatamente uma classificação**. Peça inativa aparece em `pecas` com `isActive=false` — quem decide bloquear é o consumidor, não o Registry.

---

## 5. Fluxo interno

```mermaid
sequenceDiagram
    participant S as Supplies (Requisição/NF)
    participant C as Cliente REST no Supplies
    participant R as PecaBatchResource
    participant SVC as PecaService
    participant RP as PecaRepositoryImpl
    participant DB as mekano_registry

    S->>C: criar requisição com pecaUuids[]
    C->>R: POST /internal/pecas/batch
    R->>R: deduplica (LinkedHashSet)
    R->>SVC: findByIds(ids)
    SVC->>RP: find("uuid in ?1", ids)
    RP-->>SVC: List<Peca> (inclusive inativas)
    SVC-->>R: peças encontradas
    R->>R: partition: pecas / naoEncontradas
    R-->>C: 200 PecaBatchResponse
    alt UUID não encontrado
        C-->>S: 404
    else Peça inativa
        C-->>S: 409
    else Timeout / 5xx / JSON inválido
        C-->>S: 503
    end
```

---

## 6. Regras e erros

| Situação | Resposta |
|---|---|
| Lista vazia | `400` (`@NotEmpty`) |
| Mais de 100 UUIDs | `400` (`@Size`) |
| Elemento `null` na lista | `400` |
| UUID inexistente | `200` com o UUID em `naoEncontradas` (não é `404` no Registry) |
| Peça inativa | `200` com `isActive=false` em `pecas` |
| Qualquer outro erro | RFC 7807 via `ApiExceptionMapper` |

Erros seguem **RFC 7807** (`application/problem+json`). O Registry não usa `422`.

Timeout do cliente no Supplies: `REGISTRY_TIMEOUT_MS`, padrão `3000 ms`.

---

## 7. Quem consome qual endpoint

| Consumidor | Cenário | Uso da resposta |
|---|---|---|
| Supplies — requisição de compra | Validar os UUIDs informados antes de criar a requisição | `naoEncontradas` → `404`; `isActive=false` → `409` |
| Supplies — NF de entrada | Obter descrição/valorUnitario para os itens | `pecas[]` |
| Futuro Orçamento | Validar e precificar peças do diagnóstico | `pecas[]` + `valorUnitario` |
| Futuro Ordem de Serviço | Exibir descrição das peças consumidas | `pecas[]` |

Fluxo ponta a ponta:

```text
Supplies  POST /api/v4/internal/pecas/batch  → Registry
Registry  200 { pecas: [...], naoEncontradas: [...] }
Supplies  decide: 404 (inexistente) | 409 (inativa) | segue com o catálogo
Supplies  POST /api/v4/internal/estoque/movimentos → reserva/consumo (EstoqueResource.md)
```

> O batch **não consulta estoque** e **não cria** movimentos. Ele só responde “essa peça existe no catálogo, e qual é seu preço?”.

---

## 8. Relação com o monólito `Mekano-API`

| Monólito | Registry (Fase 4) |
|---|---|
| RF12: CRUD de peças/insumos no mesmo banco do estoque | Catálogo separado; batch expõe só o que o Supplies precisa |
| RF14/RF15: requisição e NF referenciam peças | Um lote valida todos os UUIDs de uma vez |
| `PecaRepositoryPort.findById(...)` (chamadas isoladas) | `findByIds(...)` + deduplicação em um único HTTP request |
| EventStorming “Serviço Incluído” / “Peças disponíveis reservados” | Catálogo aqui, reserva no Supplies |

Os DTOs acima **não existem literalmente no monólito** — o batch é um contrato novo da Fase 4, justificado pelas RFs e pelo EventStorming.

---

## 9. Fontes

- `registry-rest/.../PecaBatchResource.java`, `dto/PecaBatchRequest.java`, `dto/PecaBatchResponse.java`, `dto/PecaBatchItemResponse.java`, `mapper/PecaDtoMapper.java`
- `registry-application/.../PecaService.java` (`findByIds`)
- `registry-infrastructure/.../PecaRepositoryImpl.java`
- `docs/04-contratos-api.md` (§6 e §9), `docs/adr/ADR-003-catalogo-de-pecas.md`, `docs/adr/ADR-004-comunicacao-rest.md`, `resources/PecaResource.md`
- `Mekano-API/docs/MEKANO_DOCUMENTATION.md` (RF12/RF14/RF15), `docs/EventStorming_Mermaid.md`
- Supplies: `docs/resources/EstoqueResource.md` e `docs/resources/RequisicaoCompraResource.md`
