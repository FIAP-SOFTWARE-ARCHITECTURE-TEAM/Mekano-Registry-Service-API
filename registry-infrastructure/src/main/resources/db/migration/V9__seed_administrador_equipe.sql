-- V9__seed_administrador_equipe.sql
-- RN-063 (CR-008, ADR-003): o PRIMEIRO administrador nasce do seed, porque o
-- cadastro da equipe (POST /usuarios-equipe) exige um administrador autenticado.
--
-- Credencial de DEMONSTRACAO documentada (docs/resources/UsuarioEquipeResource.md e README):
--   usuario: admin
--   senha:   conhecida e documentada, so para dados ficticios
-- RISCO ACEITO pela ADR-003 (senha de demonstracao conhecida, dados ficticios, seed
-- aceito em todos os ambientes). No banco vai SOMENTE o hash bcrypt (custo 12) com sal;
-- a senha em claro nao esta nesta migration.
-- Usuario e senha de demonstracao sao PROPOSTOS ("a definir na task", DATA_MODEL 2.3.5).

INSERT INTO usuarios_equipe (
    uuid, usuario, nome, senha_hash, perfil,
    is_active, created_at, created_by
)
VALUES (
    '77777777-7777-7777-7777-777777777777',
    'admin',
    'Administrador Mekano',
    '$2a$12$eNXUAnPDWynxZTtFWi99EOsQ7Dir1O82S1xu0SgkXbg7R5T8I2MQO',
    'administrador',
    TRUE,
    CURRENT_TIMESTAMP,
    'SEED'
)
ON CONFLICT DO NOTHING;
