# ServicoResource — catálogo de serviços

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/ServicoResource.java`
**Base:** `http://localhost:8081/api/v4` · **Path do resource:** `/servicos`
**Porta de entrada:** `ServicoServicePort` → `ServicoService`
**Tabela:** `servicos` (banco `mekano_registry`)

---

## 1. Finalidade

Mantém o catálogo de tipos de serviço da oficina (nome, descrição opcional e valor unitário). É a tabela de preços que a futura Ordem de Serviço / Orçamento usa para compor valores.

> **Esse resource existe pois** o RF03 do monólito (`Gerenciar Serviços`: nome, descrição e valor unitário maior que zero) definiu o catálogo de serviços, e o RF05/RF06 permitem incluir serviços na OS e gerar o orçamento. Na Fase 4, esse catálogo foi isolado aqui: o Registry não cria OS, não calcula orçamento e não emite cobrança — apenas fornece o serviço e seu preço.

> **Autenticação (RN-046-4):** `@RolesAllowed` em todos os métodos. Perfis do JWT (claim `groups`); o `administrador` e listado explicitamente em cada operação (herda recepcionista, mecânico e almoxarife, RN-046). Sem token ou com token inválido: `401` (`application/problem+json`, ERR-070); perfil sem permissão: `403`. Matriz completa em `specs/SECURITY.md` §2.2. Escrita (`POST`, `PUT`, `DELETE`, `PATCH .../reativar`): `administrador`. Leitura (`GET`): `recepcionista`, `mecanico`, `administrador`, `service:os`.

---

## 2. Endpoints

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/servicos` | `201` + `Location` | `400`, `409` | Cadastra serviço ativo |
| `GET` | `/api/v4/servicos?page=0&size=20&sort=nome,asc&nome=Troca&isActive=true` | `200` | — | Lista paginada e filtrada |
| `GET` | `/api/v4/servicos/{uuid}` | `200` | `404` | Busca por UUID (inclusive inativo) |
| `PUT` | `/api/v4/servicos/{uuid}` | `200` | `400`, `404`, `409` | Substitui nome, descrição e valor |
| `DELETE` | `/api/v4/servicos/{uuid}` | `204` | `404` | Soft delete (`isActive=false`, `deletedAt`) |
| `PATCH` | `/api/v4/servicos/{uuid}/reativar` | `204` | `404`, `409` | Reativa; `409` se outro ativo usar o nome |

Paginação: `page` default `0`, `size` default `20`, máximo `100` (acima limita; `size <= 0` → `20`).

Filtros: `nome` (contém, case-insensitive) e `isActive`. Ordenação aceita: `nome`, `valorUnitario`, `createdAt` — **`descricao` não é aceita**; campo inválido cai para `nome`.

---

## 3. DTOs de entrada

### `CreateServicoRequest` / `UpdateServicoRequest`

Campos idênticos nos dois DTOs (`PUT` é substituição completa):

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `nome` | `String` | `@NotBlank`, `@Size(max=255)` | Único entre serviços ativos; `strip()` aplicado |
| `descricao` | `String` | `@Size(max=255)` | Opcional; em branco vira `null` no domínio |
| `valorUnitario` | `BigDecimal` | `@NotNull`, `@DecimalMin("0.00")` exclusivo, `@Digits(10,2)` | Maior que zero |

```json
{
  "nome": "Troca de Óleo",
  "descricao": "Troca de óleo e filtro",
  "valorUnitario": 150.00
}
```

`ServicoDtoMapper.toCommand()` → `CreateServicoCommand`/`UpdateServicoCommand`. `ServicoService` normaliza o nome com `strip()`, chama `Servico.create()`/`reconstitute()` (validação de domínio) e só então checa `existsByNome()`/`existsByNomeAndIdNot()`.

> A descrição é opcional: `Servico.create()` converte branco/nulo em `null`. Já nome e valor passam também pela validação de domínio (`Servico.validar`), que gera `400` se nome vazio ou valor `<= 0`.

---

## 4. DTOs de saída

### `ServicoResponse`

`uuid`, `nome`, `descricao`, `valorUnitario`, `isActive`, `createdAt`.

```json
{
  "uuid": "33333333-3333-3333-3333-333333333333",
  "nome": "Troca de Óleo",
  "descricao": "Troca de óleo e filtro",
  "valorUnitario": 150.00,
  "isActive": true,
  "createdAt": "2026-11-26T10:00:00"
}
```

### `ServicoPageResponse`

`content: ServicoResponse[]`, `page`, `size`, `totalElements`, `totalPages`.

---

## 5. Regras de domínio — por que cada uma existe

| Regra | Onde | Por que existe |
|---|---|---|
| Nome único entre ativos | `existsByNome()` + índice parcial `ux_servicos_nome_active` | O nome identifica o serviço em orçamentos e na média de execução por tipo (RF11). |
| Nome normalizado (`strip`) | `ServicoService.normalize()` | Evita duplicatas por espaços. |
| Valor > 0 | Bean Validation + `Servico.validar()` | RF03/RF06: o valor entra no cálculo do orçamento. |
| Descrição opcional | `Servico.create()` | Nem todo serviço precisa de detalhamento; o catálogo só exige nome e preço. |
| Soft delete | `DELETE` → `isActive=false` | Serviços usados em OS antigas não podem desaparecer do histórico. |
| Reativação com conflito | `existsByNomeAndIdNot()` | Se outro serviço ativo tomou o nome, reativar geraria duplicidade. |

---

## 6. Fluxo interno

```mermaid
sequenceDiagram
    participant C as Administrador / futuro serviço de OS
    participant R as ServicoResource
    participant M as ServicoDtoMapper
    participant S as ServicoService
    participant RP as ServicoRepositoryImpl
    participant DB as mekano_registry

    C->>R: POST /servicos (CreateServicoRequest)
    R->>M: toCommand(request)
    R->>S: create(command) [@Transactional]
    S->>S: nome = normalize + Servico.create (valida campos)
    S->>RP: existsByNome(nome)
    alt Nome já ativo
        S-->>R: AppException(409)
    else Livre
        S->>RP: create(servico) → INSERT
        R-->>C: 201 + Location + ServicoResponse
    end
    Note over DB: tabela servicos é catálogo; não há vínculo com OS aqui
```

---

## 7. Erros

| Situação | Resposta |
|---|---|
| Nome em branco, valor `<= 0`, mais de 10 inteiros ou 2 decimais | `400` |
| Nome já cadastrado (criação/edição/reativação) | `409` (`servico.already.exists`) |
| UUID inexistente | `404` (`servico.not.found`) |
| Violação da constraint única no `INSERT`/`UPDATE` | convertida para `409` |

Erros seguem **RFC 7807** (`application/problem+json`). Não há `422` neste serviço.

---

## 8. Quem consome qual endpoint

| Consumidor | Cenário | Endpoint |
|---|---|---|
| Administrador | Manter tabela de preços de serviços | `POST`, `GET`, `PUT`, `DELETE`, `PATCH /reativar` |
| Futuro serviço de OS | Incluir serviços no diagnóstico (RF05) | `GET /servicos?isActive=true` |
| Futuro Orçamento | Compor valor de serviços (RF06) | `GET /servicos/{uuid}` |
| Futuro relatório gerencial | Tempo médio por tipo de serviço (RF11) | `GET /servicos/{uuid}` para descrição do tipo |

```text
GET /api/v4/servicos?nome=Troca&isActive=true  → seleciona serviços para a OS
GET /api/v4/servicos/{uuid}                    → orçamento lê valorUnitario
```

> O Registry **não** calcula total de orçamento, não aplica desconto e não emite cobrança (RF17). Isso pertence ao serviço de OS/orçamento.

---

## 9. Relação com o monólito `Mekano-API`

| Monólito | Registry (Fase 4) |
|---|---|
| RF03: gerenciar serviços (nome, descrição, valor > 0) | `ServicoResource` com as mesmas regras |
| RF05/RF06: incluir serviços na OS e orçar | Consomem `valorUnitario` daqui |
| RF11: tempo médio por tipo de serviço | Usa o nome do catálogo como tipo |
| `EventStorming`: “Serviço Incluído” | Serviço é referenciado por UUID |
| Roles `admin` | `administrador` (escrita) e demais perfis da matriz (leitura), via `@RolesAllowed` |

Os DTOs acima **não existem literalmente no monólito**; as RFs/eventos apenas justificam o contrato.

---

## 10. Fontes

- `registry-rest/.../ServicoResource.java`, `dto/CreateServicoRequest.java`, `dto/UpdateServicoRequest.java`, `dto/ServicoResponse.java`, `dto/ServicoPageResponse.java`, `mapper/ServicoDtoMapper.java`
- `registry-application/.../ServicoService.java`
- `registry-domain/.../Servico.java`
- `registry-infrastructure/.../ServicoRepositoryImpl.java`, `db/migration/V4__create_servicos.sql`
- `docs/04-contratos-api.md`, `docs/00-escopo.md`
- `Mekano-API/docs/MEKANO_DOCUMENTATION.md` (RF03/RF05/RF06/RF11), `docs/EventStorming_Mermaid.md`
