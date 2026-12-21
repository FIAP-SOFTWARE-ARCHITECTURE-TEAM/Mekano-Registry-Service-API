# Credencial somente leitura para a funcao de login (ADR-012, ADR-020)

A funcao de login (Mekano-Serverless) consulta diretamente o banco do Registry. Ela usa um role
proprio, **somente leitura e restrito por coluna**, criado pela migration `V11__usuario_leitura_login.sql`.

## O que a migration cria

- Role `registry_login_ro` (nome proposto), criado **NOLOGIN e sem senha**: nenhum segredo vai para o repositorio.
- `default_transaction_read_only = on` para o role, alem de nenhum privilegio de escrita.
- `REVOKE ALL` em todas as tabelas; `GRANT USAGE` no schema `public`.
- `SELECT` apenas nas colunas necessarias ao login:
  - `clientes`: `uuid, cpf, nome, is_active, deleted_at, perfis`
  - `usuarios_equipe`: `uuid, usuario, nome, senha_hash, perfil, is_active, deleted_at`
- Nada mais e legivel (email, telefone, endereco, veiculos, pecas etc.).

## Pre-requisito: CREATEROLE na migration

A `V11` executa `CREATE ROLE`. O usuario com o qual o Flyway roda as migrations (o mesmo da aplicacao,
`REGISTRY_DB_USER`) precisa ter o atributo **CREATEROLE** (ou ser superusuario).

- Banco local (docker-compose) e master do RDS (`rds_superuser`): ja atendem.
- Se o usuario das migrations for restrito e nao tiver CREATEROLE, a `V11` falha, o Flyway aborta e **a aplicacao
  nao sobe** (`migrate-at-start=true`). Conceda o atributo antes do deploy, uma vez, por quem opera o banco:
  `ALTER ROLE <usuario_das_migrations> CREATEROLE;` (ou crie o role `registry_login_ro` manualmente com o mesmo
  `CREATE ROLE ... NOLOGIN` da migration; ela detecta que ele existe e so aplica os `GRANT`).
- Quem cria o role passa a poder administra-lo; e esse mesmo usuario (ou o master) que executa o `ALTER ROLE` abaixo.

## Ativacao (fora da migration, por quem opera o banco)

O role nasce sem login e sem senha, entao a funcao de login **ainda nao consegue conectar**. A senha e definida
uma vez por ambiente, fora do repositorio, via AWS Secrets Manager:

1. **Gerar a senha** (aleatoria, sem aspas nem barra invertida para nao quebrar o SQL):
   `aws secretsmanager get-random-password --password-length 32 --exclude-punctuation --query RandomPassword --output text`
2. **Guardar no Secrets Manager** (um segredo por ambiente, p. ex. `mekano/registry/login-ro`, com
   `username=registry_login_ro`, `password`, host, porta e dbname). Quem provisiona o segredo e o repositorio
   do emissor (Mekano-Serverless); a funcao o le por IAM de permissao minima.
3. **Aplicar no banco** com o usuario que tem CREATEROLE (ou o master), lendo a senha do segredo e **sem** deixa-la em
   historico de shell nem em arquivo versionado:

   ```sql
   ALTER ROLE registry_login_ro WITH LOGIN PASSWORD '<senha-do-secrets-manager>';
   ```

   Prefira `\password registry_login_ro` no `psql` (envia o hash, a senha nao aparece no log do servidor) ou
   verifique que `log_statement` nao esta registrando DDL com a senha em texto.
4. **Rotacao:** gerar nova senha, atualizar o segredo e repetir o `ALTER ROLE`; a funcao passa a ler o novo valor.
   O `ALTER ROLE ... PASSWORD` nao e uma migration de proposito: a senha nunca entra no Flyway nem no Git.

A function recebe a connection string via Secrets Manager e deve conectar com esse role.

## Hash de senha da equipe

- Algoritmo: bcrypt, custo 12, formato `$2a$12$...` (auto-descritivo; a function valida so com o hash).
- A API nunca devolve a senha nem o hash. Senha com no maximo 72 bytes (limite do bcrypt).

## Seed de demonstracao (ADR-003, risco aceito)

A migration `V9` cria o administrador `admin` (uuid `77777777-7777-7777-7777-777777777777`) so com o hash.
Senha de demonstracao: `Mekano@Admin2026`. **Trocar/inativar fora do ambiente de demonstracao.**

## Validacao

`PostgresMigrationsTest` (PostgreSQL 16 embarcado, sem Docker) conecta como `registry_login_ro` e prova:
le somente as colunas concedidas, nao escreve, nao cria tabela e nao le outras tabelas.
