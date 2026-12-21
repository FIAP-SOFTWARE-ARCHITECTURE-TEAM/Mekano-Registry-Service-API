# ClienteResource — cadastro de clientes

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/ClienteResource.java`
**Base:** `http://localhost:8081/api/v4` (`quarkus.rest.path=/api/v4`) · **Path do resource:** `/clientes`
**Porta de entrada:** `ClienteServicePort` → `ClienteService`
**Tabela:** `clientes` (banco `mekano_registry`)

---

## 1. Finalidade

Este resource é a **única porta de entrada HTTP para o cadastro de clientes**. Ele guarda identificação, contato e endereço — os dados que a futura Ordem de Serviço / Orçamento precisa para identificar o cliente e enviar o orçamento por e-mail.

> **Esse resource existe pois** o RF01 do monólito (`Gerenciar Clientes`: cadastro, edição, consulta e exclusão, com CPF único e formato validado) precisou ser desacoplado do fluxo de OS. No `Mekano-API`, `ClienteService` ainda publica `ClienteCriadoEvent`; o Registry não publica esse evento — aqui o cliente é apenas dado mestre consultável. O EventStorming do monólito registra o passo “Cliente Identificado” logo após a OS ser criada: é esse dado que este resource disponibiliza.

> **Autenticação (RN-046-4):** `@RolesAllowed` em todos os métodos. Perfis do JWT (claim `groups`); o `administrador` e listado explicitamente em cada operação (herda recepcionista, mecânico e almoxarife, RN-046). Sem token ou com token inválido: `401` (`application/problem+json`, ERR-070); perfil sem permissão: `403`. Matriz completa em `specs/SECURITY.md` §2.2. Escrita (`POST`, `PUT`): `recepcionista`, `administrador`. Leitura (`GET` lista e por UUID): `recepcionista`, `administrador` e os serviços `service:os` e `service:billing` (o Billing consulta `GET /clientes/{uuid}` para obter o telefone do aviso). `DELETE` e `PATCH .../reativar`: `administrador`. `PATCH .../documento`: só `administrador` (verificação em `Perfis.exigir`, para devolver o erro específico ERR-074).

---

## 2. Endpoints

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/clientes` | `201` + `Location` | `400`, `409` | Cria cliente ativo com UUID gerado |
| `GET` | `/api/v4/clientes?page=0&size=20&sort=nome,asc&nome=…&isActive=true` | `200` | — | Lista paginada e filtrada |
| `GET` | `/api/v4/clientes/{uuid}` | `200` | `404` | Busca por UUID (inclusive inativo) |
| `PUT` | `/api/v4/clientes/{uuid}` | `200` | `400`, `404` | Atualiza nome, e-mail, telefone e endereço |
| `DELETE` | `/api/v4/clientes/{uuid}` | `204` | `404` | Soft delete: `isActive=false` + `deletedAt` |
| `PATCH` | `/api/v4/clientes/{uuid}/reativar` | `204` | `404`, `409` | Volta `isActive=true` e limpa `deletedAt` |
| `PATCH` | `/api/v4/clientes/{uuid}/documento` | `200` | `400`, `401`, `403`, `404`, `409` | Correção administrativa do CPF (RN-034, RN-058); só `administrador`; grava auditoria |

Paginação: `page` default `0` (negativo vira `0`), `size` default `20`, **máximo `100`** (acima disso é limitado, não erro; `size <= 0` cai para `20`).

Filtros e ordenação:

- `nome`: contém, case-insensitive.
- `isActive`: `true`/`false`.
- `sort`: `campo,asc|desc`; campos permitidos: `nome`, `email`, `createdAt`. Campo fora da lista cai silenciosamente para `nome`; direção diferente de `desc` é `asc`.

---

## 3. DTOs de entrada

### `CreateClienteRequest`

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `nome` | `String` | `@NotBlank`, `@Size(max=255)` | Obrigatório |
| `cpf` | `String` | `@NotBlank`, `@Pattern(\d{11})` | 11 dígitos; única regra de unicidade entre clientes ativos |
| `email` | `String` | `@NotBlank`, `@Email`, `@Size(max=255)` | Obrigatório |
| `telefone` | `String` | `@NotBlank`, `@Pattern(\d{10,11})` | Obrigatório (RN-061): DDD + número, sem máscara nem DDI; DDD válido |
| `endereco` | `EnderecoRequest` | `@NotNull`, `@Valid` | Objeto obrigatório |

`EnderecoRequest`: `logradouro`, `cidade`, `uf` (2 letras) e `cep` (`ddddd-ddd` ou 8 dígitos) são obrigatórios; `numero`, `complemento` e `bairro` são opcionais.

```json
{
  "nome": "Cliente Exemplo",
  "cpf": "52998224725",
  "email": "cliente.exemplo@mekano.com.br",
  "telefone": "11999999999",
  "endereco": {
    "logradouro": "Rua Exemplo",
    "numero": "100",
    "bairro": "Centro",
    "cidade": "São Paulo",
    "uf": "SP",
    "cep": "01001000"
  }
}
```

`ClienteDtoMapper.toCommand()` produz `CreateClienteCommand`; `ClienteService.execute()` valida `existsByCpf()` antes de `Cliente.create()`.

### `CorrigirDocumentoRequest` (`PATCH /clientes/{uuid}/documento`)

| Campo | Tipo | Validação | Observação |
|---|---|---|---|
| `valorNovo` | `String` | CPF válido (dígitos verificadores), 11 dígitos | Substitui o CPF; `400` (ERR-006) se inválido ou vazio |

Regras: só `administrador` (`403` caso contrário, ERR-074); `404` se o cliente não existe; `409` (ERR-050) se o CPF já pertence a outro cliente **ativo**. Cada correção grava em `clientes_correcoes_documento` o valor anterior, o novo, o `sub` do administrador (claim do JWT) e a data (V10). Fora do `PATCH`, o CPF continua imutável (`PUT` não o altera).

### `UpdateClienteRequest`

Mesmos campos de `CreateClienteRequest`, **sem `cpf`**: o CPF é imutável (`UpdateClienteCommand` não o carrega). `PUT` é substituição completa — nome, e-mail e endereço precisam vir preenchidos.

```json
{
  "nome": "Cliente Exemplo Atualizado",
  "email": "novo.email@mekano.com.br",
  "telefone": "11988888888",
  "endereco": {
    "logradouro": "Rua Nova",
    "numero": "200",
    "bairro": "Centro",
    "cidade": "São Paulo",
    "uf": "SP",
    "cep": "01001000"
  }
}
```

---

## 4. DTOs de saída

### `ClienteResponse`

`uuid`, `nome`, `cpf`, `email`, `telefone`, `endereco` (`EnderecoResponse`: logradouro, numero, complemento, bairro, cidade, uf, cep), `isActive`, `createdAt`.

> O Response **não inclui** `updatedAt`, `deletedAt` nem campos de auditoria, embora existam na tabela.

```json
{
  "uuid": "11111111-1111-1111-1111-111111111111",
  "nome": "Cliente Exemplo",
  "cpf": "52998224725",
  "email": "cliente.exemplo@mekano.com.br",
  "telefone": "11999999999",
  "endereco": {
    "logradouro": "Rua Exemplo",
    "numero": "100",
    "complemento": null,
    "bairro": "Centro",
    "cidade": "São Paulo",
    "uf": "SP",
    "cep": "01001000"
  },
  "isActive": true,
  "createdAt": "2026-11-26T10:00:00"
}
```

### `ClientePageResponse`

`content: ClienteResponse[]`, `page`, `size`, `totalElements`, `totalPages`. `totalPages` é calculado com `Math.ceil(totalElements / size)`.

---

## 5. Regras de domínio — por que cada uma existe

| Regra | Onde | Por que existe |
|---|---|---|
| CPF com 11 dígitos | `Cpf` (VO) + `@Pattern` | RF01 exige validação de formato; no monólito o CPF/CNPJ era identificador da OS. |
| CPF imutável | `Cliente.cpf` é `final`; ausente no `UpdateClienteRequest` | Trocar o identificador mudaria o histórico de OS/orçamentos que referenciam o cliente. |
| CPF único **entre ativos** | `existsByCpf()` + índice parcial `ux_clientes_cpf_active` | O mesmo CPF pode existir em registros inativos, mas só um pode estar ativo. Reativar com CPF ocupado por outro ativo → `409`. |
| Soft delete | `DELETE` → `isActive=false`, `deletedAt` | Preserva o vínculo histórico de veículos e futuras OS; não há remoção física. |
| `GET /{uuid}` retorna inativos | `findById()` filtra só `uuid` | Permite reconstituir histórico; filtre por `isActive` na listagem. |
| Cliente ativo para vincular veículo | `VeiculoService.execute()` consulta este repositório | Um veículo de cliente inativo não deve entrar em nova OS (RF02/RF04). |

---

## 6. Fluxo interno

```mermaid
sequenceDiagram
    participant C as Atendente / futuro serviço de OS
    participant R as ClienteResource
    participant M as ClienteDtoMapper
    participant S as ClienteService
    participant RP as ClienteRepositoryImpl
    participant DB as mekano_registry

    C->>R: POST /clientes (CreateClienteRequest)
    R->>M: toCommand(request)
    M-->>R: CreateClienteCommand
    R->>S: execute(command) [@Transactional]
    S->>RP: existsByCpf(cpf)
    alt CPF já ativo
        RP-->>S: true
        S-->>R: AppException(409)
    else livre
        S->>S: Cliente.create(...) → UUID + isActive=true
        S->>RP: create(cliente) → INSERT + flush
        RP-->>S: Cliente
        S-->>R: Cliente
        R-->>C: 201 + Location + ClienteResponse
    end
    Note over DB: índice ux_clientes_cpf_active protege a corrida
```

---

## 7. Erros

| Situação | Resposta |
|---|---|
| Campo obrigatório ausente, CPF/e-mail/CEP/UF inválido | `400` |
| CPF já cadastrado (criação) ou já em uso por outro ativo (reativação) | `409` (`cliente.already.exists`) |
| UUID inexistente em `GET`/`PUT`/`DELETE`/`PATCH` | `404` (`cliente.not.found`) |
| Violação da constraint única no `INSERT` | convertida para `409` |

Erros seguem **RFC 7807** (`application/problem+json`) via `ApiExceptionMapper` / `ValidationExceptionMapper` / `ProblemDetail`. Não há código `422` neste serviço — regras de negócio viram `400` ou `409`.

---

## 8. Quem consome qual endpoint

| Consumidor | Cenário | Endpoint |
|---|---|---|
| Atendente (painel/Postman) | Cadastrar e manter clientes | `POST`, `GET`, `PUT`, `DELETE`, `PATCH /reativar` |
| Futuro serviço de Ordem de Serviço | Identificar o cliente na abertura da OS (RF04) e enviar orçamento por e-mail (RF06) | `GET /clientes/{uuid}` ou `GET /clientes?…` |
| Futuro serviço de Orçamento | Recuperar e-mail/contato para aprovação/reprovação (RF07) | `GET /clientes/{uuid}` |
| Registry (interno) | Validar cliente ativo antes de criar veículo | `ClienteRepositoryPort.existsByCpf/findById` — sem HTTP |

Sequência típica de identificação:

```text
GET  /api/v4/clientes?nome=Exemplo&isActive=true  → localiza o cliente
POST /api/v4/clientes                             → se não existir, cadastra (RF01)
GET  /api/v4/clientes/{uuid}                      → OS/orçamento consome
```

---

## 9. Relação com o monólito `Mekano-API`

| Monólito | Registry (Fase 4) |
|---|---|
| RF01: gerenciar clientes (CPF único, formato validado) | `ClienteResource` com CPF imutável e unicidade entre ativos |
| `ClienteService` publica `ClienteCriadoEvent` via `EventPublisher` | Registry **não** publica eventos; é catálogo consultável |
| `Cliente` com `Cpf`, `Email`, `Telefone`, `Endereco` como VOs | Mesmos VOs em `registry-domain` |
| EventStorming: “Cliente Identificado” | `GET /clientes/{uuid}` para a futura OS |
| Roles `admin`/`atendente` | Perfis da spec: `recepcionista`, `administrador`, `service:os`, `service:billing` (`@RolesAllowed`) |

Os DTOs e eventos acima **não existem literalmente com estes nomes no monólito**; as RFs e os eventos de domínio são apenas a fonte da justificativa compartilhada.

---

## 10. Fontes

- `registry-rest/.../ClienteResource.java`, `dto/CreateClienteRequest.java`, `dto/UpdateClienteRequest.java`, `dto/ClienteResponse.java`, `dto/ClientePageResponse.java`, `dto/EnderecoRequest.java`, `mapper/ClienteDtoMapper.java`
- `registry-application/.../ClienteService.java`
- `registry-domain/.../Cliente.java`, `valueobject/Cpf.java`, `Email.java`, `Telefone.java`, `Endereco.java`
- `registry-infrastructure/.../ClienteRepositoryImpl.java`, `db/migration/V1__create_clientes.sql`
- `docs/04-contratos-api.md`, `docs/00-escopo.md`
- `Mekano-API/docs/MEKANO_DOCUMENTATION.md` (RF01/RF04/RF06/RF07), `docs/EventStorming_Mermaid.md`, `mekano-application/.../cliente/ClienteService.java`
