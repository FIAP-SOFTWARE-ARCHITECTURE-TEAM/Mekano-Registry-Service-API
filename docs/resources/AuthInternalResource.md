# AuthInternalResource (rotas internas do login)

**Base:** `/api/v4/internal/auth` (CR-011, ADR-025; API_CONTRACTS 4.12 e 4.13)
**Perfil:** somente `service:auth`. O administrador e os demais serviços recebem 403.

A função de login (Mekano-Serverless) não acessa o banco do Registry: ela assina um token `service:auth` de curta duração e chama estas rotas.

| Rota | Corpo | Respostas |
|---|---|---|
| `POST /clientes/consulta` | `{"cpf": "..."}` | 200 `{uuid, nome, ativo, perfil}`; 400; 401; 403; 404 |
| `POST /equipe/verificacao` | `{"usuario": "...", "senha": "..."}` | 200 `{uuid, nome, perfil}`; 400; 401; 403 |

- CPF vai no corpo, nunca na URL. CPF, usuário e senha não são logados.
- A senha é conferida aqui (bcrypt, custo 12); o hash nunca é devolvido. Usuário inexistente, inativo e senha errada respondem o mesmo 401; o usuário inexistente gasta um hash dummy.
- O 404 e o 401 de negócio levam `X-Mekano-Auth-Result` (`not-found`, `invalid-credentials`). Sem o cabeçalho, a função de login trata a resposta como falha do Registry e responde 503.

## Exposição na rede

O Ingress recusa `/api/registry/internal` (`k8s/base/ingress-internal-block.yaml`). A função de login entra pelo Service `mekano-registry-internal`, um NLB interno da VPC (`k8s/base/service-internal.yaml`). Os demais serviços usam o DNS interno do cluster.
