-- Marca como recebidas as faturas do delivery em aberto de um restaurante (ADR 0017), depois do
-- pagamento combinado por fora (Pix ou transferência). Com a fatura vencida paga, o link de delivery
-- volta a aceitar pedidos na hora.
--
-- Uso (na raiz do repositório, com o banco de destino):
--   psql "$DATABASE_URL" -v slug=sakura-sushi -f docs/operacao/receber-fatura-delivery.sql
--
-- O teste DeliveryBillingScriptTest roda este mesmo arquivo a cada build.
UPDATE delivery_invoice i
SET paid_at = now()
FROM establishment e
WHERE e.id = i.establishment_id
  AND e.slug = :'slug'
  AND i.paid_at IS NULL
RETURNING e.name AS restaurante, i.due_date AS vencimento, round(i.amount_cents / 100.0, 2) AS fatura_reais;
