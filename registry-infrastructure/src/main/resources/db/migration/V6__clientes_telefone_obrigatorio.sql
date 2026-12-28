-- V6__clientes_telefone_obrigatorio.sql
-- RN-061 (CR-003, CR-004): o telefone do cliente e obrigatorio e tem somente
-- digitos, 10 ou 11, com DDD e sem DDI (o Billing acrescenta 55 ao enviar o
-- aviso por WhatsApp). DATA_MODEL 2.3.1.

-- 1. Linhas existentes: remove mascara e DDI (55 + 12/13 digitos), mantendo o
--    numero quando ele ja e utilizavel.
UPDATE clientes
   SET telefone = regexp_replace(telefone, '[^0-9]', '', 'g')
 WHERE telefone IS NOT NULL;

UPDATE clientes
   SET telefone = substring(telefone FROM 3)
 WHERE telefone ~ '^55[0-9]{10,11}$';

-- 2. Linhas sem telefone utilizavel recebem o numero ficticio proposto pela spec
--    (DATA_MODEL 2.3.3, CR-007: 11999990001). "Utilizavel" = 10 ou 11 digitos E DDD
--    de 2 digitos valido (lista da ANATEL, a mesma do VO Telefone); sem isso uma linha
--    passaria no CHECK mas seria recusada pelo VO ao ser lida. Os dados do produto sao
--    ficticios (ADR-007). O seed V5 ja traz 11999999999, que permanece.
UPDATE clientes
   SET telefone = '11999990001'
 WHERE telefone IS NULL
    OR telefone !~ '^[0-9]{10,11}$'
    OR substring(telefone FROM 1 FOR 2) NOT IN (
        '11','12','13','14','15','16','17','18','19',
        '21','22','24','27','28',
        '31','32','33','34','35','37','38',
        '41','42','43','44','45','46','47','48','49',
        '51','53','54','55',
        '61','62','63','64','65','66','67','68','69',
        '71','73','74','75','77','79',
        '81','82','83','84','85','86','87','88','89',
        '91','92','93','94','95','96','97','98','99');

ALTER TABLE clientes ALTER COLUMN telefone TYPE VARCHAR(11);
ALTER TABLE clientes ALTER COLUMN telefone SET NOT NULL;
ALTER TABLE clientes
    ADD CONSTRAINT ck_clientes_telefone_formato CHECK (telefone ~ '^[0-9]{10,11}$');
