-- V7__clientes_perfis.sql
-- RN-062 (CR-008, ADR-020): o perfil do cliente no token e so 'cliente', valor
-- unico e nao editavel. Coluna PERFIS (nome e tipo PROPOSTOS, DATA_MODEL 2.3.1)
-- lida pela funcao de login para montar groups = ["cliente"]. A API de clientes
-- nao expoe a coluna e nenhuma API a altera; o CHECK recusa qualquer outro valor,
-- inclusive gravacao direta.

ALTER TABLE clientes
    ADD COLUMN perfis VARCHAR(30) NOT NULL DEFAULT 'cliente';

ALTER TABLE clientes
    ADD CONSTRAINT ck_clientes_perfis CHECK (perfis = 'cliente');
