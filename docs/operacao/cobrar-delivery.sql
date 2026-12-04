-- Fecha as faturas do delivery (ADR 0017): para cada restaurante cujo período já fechou, conta os
-- pedidos aceitos, calcula o mínimo e grava a fatura, com o vencimento em 5 dias úteis.
--
-- Uso (na raiz do repositório, com o banco de destino):
--   psql "$DATABASE_URL" -f docs/operacao/cobrar-delivery.sql
--
-- Fecha um período por restaurante a cada vez: se ficou mais de um período sem rodar, rode de novo
-- até não sair nenhuma linha. A conta é a mesma da estimativa da tela Assinatura (DeliveryCharge):
-- - cada pedido aceito no período (mesmo cancelado depois) pela tarifa do dia em que foi aceito;
-- - o mínimo, se o delivery esteve ligado em algum momento: inteiro num período de um mês, e
--   proporcional aos dias (sobre 30) no primeiro período, no da troca do dia e no que termina o teste;
-- - o teste grátis não é cobrado; paga-se o maior entre os pedidos e o mínimo;
-- - sem nada a cobrar, não sai fatura, mas o período avança.
-- O teste DeliveryBillingScriptTest roda este mesmo arquivo a cada build.
WITH open_period AS (
    SELECT b.id AS billing_id, b.establishment_id, e.name, e.time_zone AS zone, b.billing_day,
           b.next_billing_day, b.period_start, s.trial_ends_at, p.code AS plan_code, d.start_day,
           d.closing_day, d.closing_day::timestamp AT TIME ZONE e.time_zone AS period_end
    FROM delivery_billing b
    JOIN establishment e ON e.id = b.establishment_id
    JOIN subscription s ON s.organization_id = e.organization_id
    JOIN plan p ON p.id = s.plan_id
    CROSS JOIN LATERAL (
        SELECT start_day,
               CASE WHEN this_month > start_day THEN this_month
                    ELSE (date_trunc('month', start_day) + INTERVAL '1 month')::date + (b.billing_day - 1)
               END AS closing_day
        FROM (SELECT (b.period_start AT TIME ZONE e.time_zone)::date AS start_day) AS sd
        CROSS JOIN LATERAL (SELECT date_trunc('month', sd.start_day)::date + (b.billing_day - 1) AS this_month) AS tm
    ) AS d
    WHERE b.period_start IS NOT NULL
),
closed AS (
    SELECT o.*, GREATEST(o.period_start, o.trial_ends_at) AS billed_from
    FROM open_period o
    WHERE o.period_end <= now()
),
charged AS (
    SELECT c.*, ord.orders, ord.orders_cents,
           CASE WHEN NOT sw.switched_on THEN 0
                WHEN c.billed_from = c.period_start
                     AND (c.period_start AT TIME ZONE c.zone)::time = TIME '00:00'
                     AND (c.start_day + INTERVAL '1 month')::date = c.closing_day THEN mt.full_cents
                ELSE LEAST(mt.full_cents,
                           ROUND(mt.full_cents * FLOOR(EXTRACT(EPOCH FROM c.period_end - c.billed_from))
                                 / 2592000))::bigint
           END AS minimum_cents,
           (SELECT g.day::date
            FROM generate_series(c.closing_day + 1, c.closing_day + 30, INTERVAL '1 day') AS g (day)
            WHERE EXTRACT(ISODOW FROM g.day) < 6
              AND g.day::date NOT IN (SELECT h.day FROM national_holiday h)
            ORDER BY g.day
            OFFSET 4 LIMIT 1) AS due_date
    FROM closed c
    CROSS JOIN LATERAL (
        SELECT count(*)::int AS orders, COALESCE(sum(t.price_per_order_cents), 0)::bigint AS orders_cents
        FROM delivery_order o
        CROSS JOIN LATERAL (
            SELECT price_per_order_cents FROM delivery_tariff
            WHERE valid_from <= (o.accepted_at AT TIME ZONE c.zone)::date
            ORDER BY valid_from DESC LIMIT 1
        ) AS t
        WHERE o.establishment_id = c.establishment_id
          AND o.accepted_at >= c.billed_from AND o.accepted_at < c.period_end
    ) AS ord
    CROSS JOIN LATERAL (
        SELECT c.billed_from < c.period_end
               AND (COALESCE((SELECT w.enabled FROM delivery_switch w
                              WHERE w.establishment_id = c.establishment_id AND w.switched_at <= c.billed_from
                              ORDER BY w.switched_at DESC LIMIT 1), FALSE)
                    OR EXISTS (SELECT 1 FROM delivery_switch w
                               WHERE w.establishment_id = c.establishment_id AND w.enabled
                                 AND w.switched_at > c.billed_from AND w.switched_at < c.period_end)) AS switched_on
    ) AS sw
    CROSS JOIN LATERAL (
        SELECT CASE WHEN c.plan_code = 'delivery' THEN minimum_delivery_plan_cents
                    ELSE minimum_floor_plan_cents END AS full_cents
        FROM delivery_tariff
        WHERE valid_from <= c.closing_day - 1
        ORDER BY valid_from DESC LIMIT 1
    ) AS mt
),
invoiced AS (
    INSERT INTO delivery_invoice (id, establishment_id, period_start, period_end, orders, orders_cents,
                                  minimum_cents, amount_cents, due_date, created_at)
    SELECT gen_random_uuid(), establishment_id, period_start, period_end, orders, orders_cents, minimum_cents,
           GREATEST(orders_cents, minimum_cents), due_date, now()
    FROM charged
    WHERE GREATEST(orders_cents, minimum_cents) > 0
    RETURNING establishment_id
),
advanced AS (
    UPDATE delivery_billing b
    SET period_start     = c.period_end,
        billing_day      = COALESCE(c.next_billing_day, c.billing_day),
        next_billing_day = NULL
    FROM charged c
    WHERE b.id = c.billing_id
    RETURNING b.id
)
SELECT c.name AS restaurante,
       c.start_day AS de,
       c.closing_day - 1 AS ate,
       c.orders AS pedidos,
       round(c.orders_cents / 100.0, 2) AS pedidos_reais,
       round(c.minimum_cents / 100.0, 2) AS minimo_reais,
       round(GREATEST(c.orders_cents, c.minimum_cents) / 100.0, 2) AS fatura_reais,
       CASE WHEN GREATEST(c.orders_cents, c.minimum_cents) > 0 THEN c.due_date END AS vencimento
FROM charged c
ORDER BY c.name;
