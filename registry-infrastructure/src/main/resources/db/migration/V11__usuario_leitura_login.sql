-- V11__usuario_leitura_login.sql
-- RN-051-3 (ADR-012, ADR-016, ADR-018, CR-008): usuario de banco DEDICADO e SOMENTE
-- LEITURA da funcao de login do Mekano-Serverless. Excecao documentada a regra de
-- banco proprio por servico.
--
--  * SELECT apenas nas colunas de login de clientes (UUID, CPF, nome, status e
--    perfil) e de usuarios_equipe (login da equipe, RN-063). Sem TELEFONE nem EMAIL.
--  * Sem INSERT, UPDATE, DELETE e sem acesso a nenhuma outra tabela.
--  * Criado SEM login e SEM senha: nenhum segredo e versionado. O login e a senha
--    sao definidos fora do repositorio (Secrets Manager; ver docs/database/LOGIN-SOMENTE-LEITURA.md):
--        ALTER ROLE registry_login_ro WITH LOGIN PASSWORD '<segredo>';
--  * Nome do papel (registry_login_ro) e PROPOSTO.
--  * Exige que o usuario das migrations tenha CREATEROLE (superusuario local e
--    master do RDS tem).

DO
$$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'registry_login_ro') THEN
        CREATE ROLE registry_login_ro NOLOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;
    END IF;
END
$$;

-- Mesmo que alguem conceda escrita por engano, as transacoes do papel sao somente leitura.
ALTER ROLE registry_login_ro SET default_transaction_read_only = on;

REVOKE ALL ON ALL TABLES IN SCHEMA public FROM registry_login_ro;
GRANT USAGE ON SCHEMA public TO registry_login_ro;

GRANT SELECT (uuid, cpf, nome, is_active, deleted_at, perfis) ON clientes TO registry_login_ro;
GRANT SELECT (uuid, usuario, nome, senha_hash, perfil, is_active, deleted_at) ON usuarios_equipe TO registry_login_ro;
