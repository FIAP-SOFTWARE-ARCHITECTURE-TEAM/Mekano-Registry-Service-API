# UsuarioEquipeResource — cadastro de usuários da equipe

**Código:** `registry-rest/src/main/java/com/fiap/mekano/registry/rest/api/UsuarioEquipeResource.java`
**Base:** `http://localhost:8081/api/v4` · **Path do resource:** `/usuarios-equipe`
**Porta de entrada:** `UsuarioEquipeServicePort` → `UsuarioEquipeService`
**Tabela:** `usuarios_equipe` (banco `mekano_registry`, migration `V8`; seed `V9`; leitura de login `V11`)

---

## 1. Finalidade

A equipe da oficina (recepcionista, mecânico, almoxarife, administrador) se autentica com **usuário e senha cadastrados no Registry** (RN-063, CR-008). Este resource é a **única porta HTTP de cadastro** desses usuários. A emissão do token fica na função de login do Mekano-Serverless, que lê a tabela com o role somente leitura `registry_login_ro` (ver [`docs/database/LOGIN-SOMENTE-LEITURA.md`](../database/LOGIN-SOMENTE-LEITURA.md)).

> **Rota e campos PROPOSTOS** (`POST /usuarios-equipe`). Troca de senha, edição, inativação e listagem **não têm decisão** na spec (`ARCHITECTURE.md` §9.2 item 18) e **não existem**.

> **Autenticação:** exige JWT com perfil `administrador`. A verificação é feita em `Perfis.exigir` (e não em `@RolesAllowed`) para devolver os erros específicos: sem token ou token inválido `401` (ERR-070); outro perfil `403` (ERR-081, proposto). A checagem acontece **antes** da validação do corpo, então quem não é administrador recebe `403` e nunca `400`.

---

## 2. Endpoint

| Método | Path completo | Sucesso | Erros | Efeito |
|---|---|---|---|---|
| `POST` | `/api/v4/usuarios-equipe` | `201` | `400`, `401`, `403`, `409` | Cria usuário ativo; devolve o usuário **sem senha nem hash** |

## 3. Corpo da requisição

| Campo | Tipo | Regra | Observação |
|---|---|---|---|
| `usuario` | `String` | obrigatório, até 50 | único entre usuários **ativos** (`409`, ERR-080) |
| `nome` | `String` | obrigatório, até 150 | |
| `senha` | `String` | obrigatória, até 72 bytes (limite do bcrypt) | chega em claro só neste request (TLS); guardada **só como hash** |
| `perfil` | `String` | `recepcionista`, `mecanico`, `almoxarife` ou `administrador` | o perfil do cliente (`cliente`) não é cadastrável aqui |

Não há Bean Validation no DTO: a validação (`400`, ERR-018) é do domínio (`UsuarioEquipe.validarCadastro/validarSenha`) e roda depois da checagem de perfil e **antes** de consultar o banco e gastar o hash.

```json
{ "usuario": "maria", "nome": "Maria Souza", "senha": "<senha>", "perfil": "recepcionista" }
```

## 4. Resposta (`201`)

`UsuarioEquipeResponse`: `uuid`, `usuario`, `nome`, `perfil`, `isActive`. Nunca contém `senha` nem `senhaHash`; o `toString()` do request também não registra a senha.

## 5. Regras e segurança

- **Hash:** bcrypt, custo 12, formato `$2a$12$...` (`BcryptPasswordHasher`). Senha nunca em log nem em resposta.
- **Auditoria:** `created_by` recebe o `sub` do administrador que cadastrou (claim do JWT).
- **Unicidade:** índice parcial entre ativos; usuário inativado libera o nome.

## 6. Administrador inicial (seed) — atenção fora da demonstração

O primeiro administrador **não passa por este endpoint**: nasce da migration `V9` (usuário `admin`, uuid `77777777-7777-7777-7777-777777777777`, só o hash), por decisão de demonstração (ADR-003, risco aceito). A senha de demonstração é conhecida (consta em [`docs/database/LOGIN-SOMENTE-LEITURA.md`](../database/LOGIN-SOMENTE-LEITURA.md)).

> **Fora do ambiente de demonstração, trocar a senha ou inativar o `admin` seed** e cadastrar um administrador próprio via este endpoint **antes** de expor o serviço. Como ainda não existe endpoint de troca de senha nem de inativação (§1), a operação é feita direto no banco por quem opera o ambiente (atualizar `senha_hash` com um hash bcrypt novo, ou `is_active = false` + `deleted_at`), nunca por migration nova com senha em claro.

## 7. Testes

`UsuarioEquipeResourceTest` (REST, perfis e 401/403), `UsuarioEquipeServiceTest`, `UsuarioEquipeTest` (domínio), `UsuarioEquipeRepositoryImplTest` e `PostgresMigrationsTest` (seed e papel de leitura).
