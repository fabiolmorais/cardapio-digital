-- A cobrança do delivery por pedido aceito (ADR 0017, RF50, D2.4): as tarifas com vigência, o ciclo
-- de cada restaurante, quando o delivery foi ligado e desligado, e as faturas fechadas.

-- As tarifas valem a partir de uma data (no fuso do restaurante). O pedido é cobrado pela tarifa do
-- dia em que foi aceito; o mínimo, pela do último dia do período. Mudar o preço é uma linha nova.
CREATE TABLE delivery_tariff (
    id                          UUID    PRIMARY KEY,
    valid_from                  DATE    NOT NULL UNIQUE,
    price_per_order_cents       BIGINT  NOT NULL CHECK (price_per_order_cents > 0),
    minimum_floor_plan_cents    BIGINT  NOT NULL CHECK (minimum_floor_plan_cents >= 0),
    minimum_delivery_plan_cents BIGINT  NOT NULL CHECK (minimum_delivery_plan_cents >= 0)
);
INSERT INTO delivery_tariff (id, valid_from, price_per_order_cents, minimum_floor_plan_cents,
                             minimum_delivery_plan_cents)
VALUES (gen_random_uuid(), DATE '2026-01-01', 49, 2990, 11990);

-- Os feriados nacionais, para o vencimento em dias úteis. A lista precisa de uma linha nova por ano
-- (a Sexta-feira Santa muda); estes vão até 2030.
CREATE TABLE national_holiday (
    day  DATE        PRIMARY KEY,
    name VARCHAR(60) NOT NULL
);
INSERT INTO national_holiday (day, name)
SELECT make_date(y, m, d), name
FROM generate_series(2026, 2030) AS y
CROSS JOIN (VALUES (1, 1, 'Confraternização Universal'), (4, 21, 'Tiradentes'), (5, 1, 'Dia do Trabalho'),
                   (9, 7, 'Independência'), (10, 12, 'Nossa Senhora Aparecida'), (11, 2, 'Finados'),
                   (11, 15, 'Proclamação da República'), (11, 20, 'Dia da Consciência Negra'),
                   (12, 25, 'Natal')) AS fixed (m, d, name)
UNION ALL
SELECT day, 'Sexta-feira Santa'
FROM unnest(ARRAY[DATE '2026-04-03', DATE '2027-03-26', DATE '2028-04-14', DATE '2029-03-30',
                  DATE '2030-04-19']) AS day;

-- O ciclo da fatura do restaurante. O período aberto começa em period_start (a primeira vez que o
-- delivery foi ligado; depois, o último fechamento) e fecha à meia-noite do próximo billing_day, no
-- fuso do restaurante. O dia escolhido no meio do período fica em next_billing_day e vale a partir
-- do próximo fechamento.
CREATE TABLE delivery_billing (
    id               UUID     PRIMARY KEY,
    establishment_id UUID     NOT NULL UNIQUE REFERENCES establishment (id),
    billing_day      SMALLINT NOT NULL CHECK (billing_day BETWEEN 1 AND 28),
    next_billing_day SMALLINT CHECK (next_billing_day BETWEEN 1 AND 28),
    period_start     TIMESTAMPTZ
);

-- Quando o delivery foi ligado e desligado: o mínimo só vale nos períodos em que ele esteve ligado
-- em algum momento.
CREATE TABLE delivery_switch (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    enabled          BOOLEAN     NOT NULL,
    switched_at      TIMESTAMPTZ NOT NULL
);
CREATE INDEX delivery_switch_establishment_id_idx ON delivery_switch (establishment_id, switched_at);

-- A fatura de um período fechado: os pedidos aceitos, o mínimo e o valor (o maior dos dois). Vence
-- em 5 dias úteis; vencida sem pagamento, o link de delivery para de aceitar pedidos.
CREATE TABLE delivery_invoice (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    period_start     TIMESTAMPTZ NOT NULL,
    period_end       TIMESTAMPTZ NOT NULL,
    orders           INTEGER     NOT NULL CHECK (orders >= 0),
    orders_cents     BIGINT      NOT NULL CHECK (orders_cents >= 0),
    minimum_cents    BIGINT      NOT NULL CHECK (minimum_cents >= 0),
    amount_cents     BIGINT      NOT NULL,
    due_date         DATE        NOT NULL,
    paid_at          TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL,
    CONSTRAINT delivery_invoice_period CHECK (period_end > period_start),
    CONSTRAINT delivery_invoice_amount CHECK (amount_cents = GREATEST(orders_cents, minimum_cents)),
    CONSTRAINT delivery_invoice_period_uq UNIQUE (establishment_id, period_start)
);
-- O link de delivery confere, a cada pedido, se há fatura vencida.
CREATE INDEX delivery_invoice_unpaid_idx ON delivery_invoice (establishment_id, due_date) WHERE paid_at IS NULL;

-- Quem já ligou o delivery começa o ciclo agora, no dia 1.
INSERT INTO delivery_billing (id, establishment_id, billing_day, period_start)
SELECT gen_random_uuid(), establishment_id, 1, CASE WHEN enabled THEN now() END
FROM delivery_settings;
INSERT INTO delivery_switch (id, establishment_id, enabled, switched_at)
SELECT gen_random_uuid(), establishment_id, TRUE, now()
FROM delivery_settings
WHERE enabled;
