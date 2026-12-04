-- Anonimiza os dados pessoais de um restaurante (LGPD: o titular pede para apagar os dados).
--
-- Uso (na raiz do repositório, com o banco de destino), DEPOIS de exportar uma cópia para entregar:
--   psql "$DATABASE_URL" -v slug=sakura-sushi -f docs/operacao/anonimizar-restaurante.sql
--
-- Comandas, pedidos e chamados são permanentes (CLAUDE.md): eles ficam, sem ninguém identificável.
-- O que sai: o nome, o documento, o WhatsApp e o e-mail da empresa; a marca do restaurante; o nome,
-- o e-mail e a senha de quem só trabalha nele (quem também trabalha em outro restaurante continua
-- lá), e todos ficam desligados; as observações escritas nos pedidos; o nome e o
-- telefone dos clientes do delivery e os endereços deles; as sessões, os aparelhos e as inscrições de
-- notificação. O restaurante fica desativado (os QR Codes param) e a assinatura, cancelada.
-- Tudo numa transação: ou anonimiza tudo, ou nada.
BEGIN;

CREATE TEMP TABLE alvo ON COMMIT DROP AS
SELECT e.id AS establishment_id, e.organization_id
FROM establishment e
WHERE e.slug = :'slug';

CREATE TEMP TABLE pessoas ON COMMIT DROP AS
SELECT m.user_id
FROM membership m
JOIN alvo a ON a.establishment_id = m.establishment_id
WHERE NOT EXISTS (SELECT 1 FROM membership outra
                  WHERE outra.user_id = m.user_id AND outra.establishment_id <> a.establishment_id);

UPDATE app_user u SET name = 'Pessoa anonimizada', email = NULL, password_hash = NULL, active = FALSE
FROM pessoas p WHERE u.id = p.user_id;

-- O PIN fica (o banco exige PIN de quem é do salão), mas é só um hash, e a pessoa fica desligada.
UPDATE membership m SET active = FALSE
FROM alvo a WHERE m.establishment_id = a.establishment_id;

UPDATE organization o
SET name = 'Empresa anonimizada', document = '00000000000000', whatsapp = '00000000000',
    email = 'anonimizado-' || o.id || '@anonimizado.invalid'
FROM alvo a WHERE o.id = a.organization_id;

UPDATE establishment e
SET name = 'Restaurante anonimizado', active = FALSE, logo_path = NULL, instagram = NULL, google_review_url = NULL
FROM alvo a WHERE e.id = a.establishment_id;

UPDATE order_item i SET note = NULL
FROM alvo a WHERE i.establishment_id = a.establishment_id AND i.note IS NOT NULL;

-- O nome do cliente do balcão (ADR 0015): o banco exige um nome na comanda aberta do balcão, então
-- ele vira um texto fixo; o cartão sai.
UPDATE tab t SET customer_name = 'Cliente anonimizado', card_number = NULL
FROM alvo a WHERE t.establishment_id = a.establishment_id
  AND (t.customer_name IS NOT NULL OR t.card_number IS NOT NULL);

-- Os clientes do delivery (ADR 0016): o nome vira um texto fixo e o telefone sai; os pedidos ficam,
-- sem ninguém identificável. Os celulares identificados e os códigos enviados são apagados.
UPDATE customer c SET name = 'Cliente anonimizado', phone = NULL
FROM alvo a WHERE c.establishment_id = a.establishment_id;

DELETE FROM customer_session s USING alvo a WHERE s.establishment_id = a.establishment_id;

-- A cópia do endereço nos pedidos de entrega (D2.2) vira um texto fixo; o ponto sai. A distância e a
-- taxa ficam: não identificam ninguém, e as vendas continuam batendo.
UPDATE delivery_order d SET address_text = 'Endereço anonimizado', address_reference = NULL,
                            customer_address_id = NULL, latitude = NULL, longitude = NULL
FROM alvo a WHERE d.establishment_id = a.establishment_id AND d.address_text IS NOT NULL;

-- Os endereços de entrega salvos (D2.1): o endereço e o pino são do cliente.
DELETE FROM customer_address c USING alvo a WHERE c.establishment_id = a.establishment_id;

DELETE FROM phone_verification v USING alvo a WHERE v.establishment_id = a.establishment_id;

-- O WhatsApp (D1.4): as conversas, os links da resposta automática e as confirmações têm o telefone.
DELETE FROM whatsapp_conversation w USING alvo a WHERE w.establishment_id = a.establishment_id;

DELETE FROM customer_link l USING alvo a WHERE l.establishment_id = a.establishment_id;

DELETE FROM whatsapp_confirmation w USING alvo a WHERE w.establishment_id = a.establishment_id;

-- E a conexão do número: o restaurante fechado para de responder, e o número fica livre.
DELETE FROM whatsapp_account w USING alvo a WHERE w.establishment_id = a.establishment_id;

UPDATE refresh_token t SET revoked_at = now()
FROM alvo a WHERE t.establishment_id = a.establishment_id AND t.revoked_at IS NULL;

UPDATE device d SET revoked_at = now()
FROM alvo a WHERE d.establishment_id = a.establishment_id AND d.revoked_at IS NULL;

DELETE FROM push_subscription s USING alvo a WHERE s.establishment_id = a.establishment_id;

DELETE FROM password_reset_token r USING pessoas p WHERE r.user_id = p.user_id;

UPDATE subscription s SET status = 'CANCELED'
FROM alvo a WHERE s.organization_id = a.organization_id;

SELECT (SELECT count(*) FROM alvo) AS restaurantes, (SELECT count(*) FROM pessoas) AS pessoas_anonimizadas;

COMMIT;
