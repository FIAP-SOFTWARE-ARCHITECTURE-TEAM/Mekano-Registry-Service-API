# VeiculoResource — cadastro de veículos

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/VeiculoResource.java`
**Base:** `http://localhost:8081/api/v4` · **Path do resource:** `/veiculos`
**Porta de entrada:** `VeiculoServicePort` → `VeiculoService`
**Tabelas:** `veiculos` e `clientes` (banco `mekano_registry`)

---

## 1. Finalidade

Mantém os veículos vinculados a um cliente ativo. É a base para identificar **qual veículo entra na oficina** em uma nova Ordem de Serviço.

> **Esse resource existe pois** o RF02 do monólito (`Gerenciar Veículos`: placa única, formato validado e cliente vinculado) e o RF04 (`Criar OS` identificando cliente + veículo pela placa) dependem de um cadastro confiável. No `Mekano-API`, `VeiculoService` publica `VeiculoCriadoEvent`; no EventStorming, o passo é “Veículo Identificado”. O Registry não publica eventos — ele apenas expõe o dado para consulta.

> **Autenticação (RN-046-4):** `@RolesAllowed` em todos os métodos. Perfis do JWT (claim `groups`); o `administrador` e listado explicitamente em cada operação (herda recepcionista, mecânico e almoxarife, RN-046). Sem token ou com token inválido: `401` (`application/problem+json`, ERR-070); perfil sem permissão: `403`. Matriz completa em `specs/SECURITY.md` §2.2. Escrita (`POST`, `PUT`): `recepcionista`, `administrador`. Leitura (`GET`): `recepcionista`, `administrador`, `service:os`, `service:billing`. `DELETE` e `PATCH .../reativar`: `administrador`.

---

## 2. Endpoints

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/veiculos` | `201` + `Location` | `400`, `404`, `409` | Cria veículo para cliente existente e ativo |
| `GET` | `/api/v4/veiculos?page=0&size=20&sort=placa,asc&clienteUuid=…&placa=…&isActive=true` | `200` | — | Lista paginada e filtrada |
| `GET` | `/api/v4/veiculos/{uuid}` | `200` | `404` | Busca por UUID (inclusive inativo) |
| `PUT` | `/api/v4/veiculos/{uuid}` | `200` | `400`, `404` | Atualiza **somente** marca, modelo e ano |
| `DELETE` | `/api/v4/veiculos/{uuid}` | `204` | `404` | Soft delete (`isActive=false`, `deletedAt`) |
| `PATCH` | `/api/v4/veiculos/{uuid}/reativar` | `204` | `404`, `409` | Reativa; `409` se a placa já estiver em outro ativo |

Paginação: `page` default `0`, `size` default `20`, máximo `100` (valores acima são limitados; `size <= 0` → `20`).

Filtros: `clienteUuid` (UUID), `placa` (contém, case-insensitive), `isActive`. Campos de ordenação aceitos: `placa`, `marca`, `modelo`, `ano`, `createdAt`; campo inválido cai para `placa`.

---

## 3. DTOs de entrada

### `CreateVeiculoRequest`

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `clienteUuid` | `UUID` | `@NotNull` | Deve existir e estar ativo; senão `404`/`409` |
| `placa` | `String` | `@NotBlank`, `@Size(max=8)` | Padrão antigo `ABC1234` ou Mercosul `ABC1D23` |
| `marca` | `String` | `@NotBlank`, `@Size(max=100)` | Obrigatória |
| `modelo` | `String` | `@NotBlank`, `@Size(max=100)` | Obrigatório |
| `ano` | `Integer` | `@NotNull`, `@Min(1900)`, `@Max(2100)` | Obrigatório |

```json
{
  "clienteUuid": "11111111-1111-1111-1111-111111111111",
  "placa": "ABC1D23",
  "marca": "Volkswagen",
  "modelo": "Gol",
  "ano": 2020
}
```

Fluxo em `VeiculoService.execute()`: `clienteRepository.findById()` → verifica `isActive` → `veiculoRepository.existsByPlaca()` → `Veiculo.create()` → INSERT. A constraint parcial `ux_veiculos_placa_active` é a última linha de defesa.

### `UpdateVeiculoRequest`

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `marca` | `String` | `@Size(max=100)` | Opcional; em branco mantém o valor atual |
| `modelo` | `String` | `@Size(max=100)` | Opcional; em branco mantém o valor atual |
| `ano` | `Integer` | `@Min(1900)`, `@Max(2100)` | Opcional; `null` mantém o valor atual |

```json
{ "marca": "Fiat", "modelo": "Argo", "ano": 2022 }
```

> **Placa e cliente são imutáveis.** `VeiculoService.update()` reconstitui a entidade preservando `clienteUuid` e `placa`. Isso existe pois placa/cliente são a identidade usada pela OS (RF04); alterá-los quebraria o vínculo histórico.

---

## 4. DTOs de saída

### `VeiculoResponse`

`uuid`, `clienteUuid`, `placa`, `marca`, `modelo`, `ano`, `isActive`, `createdAt`.

```json
{
  "uuid": "22222222-2222-2222-2222-222222222222",
  "clienteUuid": "11111111-1111-1111-1111-111111111111",
  "placa": "ABC1D23",
  "marca": "Volkswagen",
  "modelo": "Gol",
  "ano": 2020,
  "isActive": true,
  "createdAt": "2026-11-26T10:00:00"
}
```

### `VeiculoPageResponse`

`content: VeiculoResponse[]`, `page`, `size`, `totalElements`, `totalPages`.

---

## 5. Regras de domínio — por que cada uma existe

| Regra | Onde | Por que existe |
|---|---|---|
| Cliente deve existir | `VeiculoService.execute()` → `404` | RF04 exige cliente identificado para abrir OS. |
| Cliente deve estar ativo | `VeiculoService.execute()` → `409` | Não faz sentido cadastrar veículo para cadastro desativado. |
| Placa normalizada e validada | `PlacaVeiculo` (VO) | Aceita `ABC1234` e `ABC1D23`; o RF02 exige validação de formato. |
| Placa única entre ativos | `existsByPlaca()` + índice parcial | Placa é o identificador do veículo na OS (RF04); duplicidade ambígua. |
| Placa e cliente imutáveis | `UpdateVeiculoRequest` não os contém | Preserva o vínculo usado em OS/orçamento já emitidos. |
| Soft delete + reativação com conflito | `markAsDeleted()` / `reactivate()` | Reativar só é seguro se nenhum outro veículo ativo ocupa a placa. |

---

## 6. Fluxo interno

```mermaid
sequenceDiagram
    participant C as Atendente / futuro serviço de OS
    participant R as VeiculoResource
    participant M as VeiculoDtoMapper
    participant S as VeiculoService
    participant VS as VeiculoRepositoryImpl
    participant CS as ClienteRepositoryImpl
    participant DB as mekano_registry

    C->>R: POST /veiculos (CreateVeiculoRequest)
    R->>M: toCommand(request)
    R->>S: execute(command) [@Transactional]
    S->>CS: findById(clienteUuid)
    alt Cliente inexistente
        CS-->>S: empty → 404
    else Cliente inativo
        CS-->>S: isActive=false → 409
    else Cliente ativo
        S->>VS: existsByPlaca(placa)
        alt Placa em uso
            S-->>R: 409
        else Livre
            S->>S: Veiculo.create(...) → UUID
            S->>VS: create(veiculo) → INSERT
            R-->>C: 201 + Location + VeiculoResponse
        end
    end
```

---

## 7. Erros

| Situação | Resposta |
|---|---|
| Campo obrigatório ausente, placa/ano inválidos | `400` |
| Cliente inexistente | `404` (`cliente.not.found`) |
| Veículo inexistente | `404` (`veiculo.not.found`) |
| Cliente inativo | `409` (`cliente.inactive`) |
| Placa duplicada (criação ou reativação) | `409` (`veiculo.placa.already.exists`) |

Erros seguem **RFC 7807** (`application/problem+json`). Não há `422` neste serviço.

---

## 8. Quem consome qual endpoint

| Consumidor | Cenário | Endpoint |
|---|---|---|
| Atendente | Cadastrar/listar veículos do cliente | `POST`, `GET`, `PUT`, `DELETE`, `PATCH /reativar` |
| Futuro serviço de OS | Localizar veículo pela placa na abertura da OS (RF04) | `GET /veiculos?placa=ABC1D23&isActive=true` |
| Futuro serviço de OS | Confirmar veículo da OS em execução/entrega (RF19) | `GET /veiculos/{uuid}` |
| Registry (interno) | Validar cliente antes de vincular | `ClienteRepositoryPort` — sem HTTP |

```text
GET /api/v4/clientes?nome=…&isActive=true → cliente (ClienteResource.md)
POST /api/v4/veiculos                 → vincula veículo ao clienteUuid
GET /api/v4/veiculos?placa=ABC1D23    → OS identifica o veículo
```

> Não existe filtro por CPF em `/veiculos`: a OS resolve o cliente primeiro em `/clientes` e depois filtra por `clienteUuid`.

---

## 9. Relação com o monólito `Mekano-API`

| Monólito | Registry (Fase 4) |
|---|---|
| RF02: gerenciar veículos (placa única, validada, cliente vinculado) | `VeiculoResource` com `PlacaVeiculo` e unicidade entre ativos |
| RF04: abrir OS identificando veículo pela placa | `GET /veiculos?placa=…&isActive=true` |
| `VeiculoService` publica `VeiculoCriadoEvent` | Registry não publica eventos |
| EventStorming “Veículo Identificado” | Consulta ao cadastro de veículos |
| Roles `admin`/`atendente` | Perfis da spec (`recepcionista`, `administrador`, serviços) via `@RolesAllowed` |

Os nomes de DTOs/eventos acima **não existem literalmente no monólito**; RFs e eventos apenas justificam o contrato.

---

## 10. Fontes

- `registry-rest/.../VeiculoResource.java`, `dto/CreateVeiculoRequest.java`, `dto/UpdateVeiculoRequest.java`, `dto/VeiculoResponse.java`, `dto/VeiculoPageResponse.java`, `mapper/VeiculoDtoMapper.java`
- `registry-application/.../VeiculoService.java`
- `registry-domain/.../Veiculo.java`, `valueobject/PlacaVeiculo.java`
- `registry-infrastructure/.../VeiculoRepositoryImpl.java`, `db/migration/V2__create_veiculos.sql`
- `docs/04-contratos-api.md`, `docs/00-escopo.md`
- `Mekano-API/docs/MEKANO_DOCUMENTATION.md` (RF02/RF04/RF19), `docs/EventStorming_Mermaid.md`, `mekano-application/.../vehicle/VeiculoService.java`
