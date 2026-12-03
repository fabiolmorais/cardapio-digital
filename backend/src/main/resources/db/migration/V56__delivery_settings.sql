-- Delivery e retirada (ADR 0016), etapa D1.1: as configurações do restaurante.

-- Uma linha por restaurante; sem linha, valem os padrões (desligado).
CREATE TABLE delivery_settings (
    id                       UUID         PRIMARY KEY,
    establishment_id         UUID         NOT NULL REFERENCES establishment (id),
    enabled                  BOOLEAN      NOT NULL,
    paused                   BOOLEAN      NOT NULL,
    pickup_address           VARCHAR(200),
    prep_minutes             INTEGER      NOT NULL CHECK (prep_minutes BETWEEN 5 AND 180),
    pay_pix                  BOOLEAN      NOT NULL,
    pay_card                 BOOLEAN      NOT NULL,
    pay_cash                 BOOLEAN      NOT NULL,
    auto_accept              BOOLEAN      NOT NULL,
    pay_on_pickup_known_only BOOLEAN      NOT NULL,
    updated_at               TIMESTAMPTZ  NOT NULL,
    CONSTRAINT delivery_settings_establishment_uq UNIQUE (establishment_id),
    CONSTRAINT delivery_settings_enabled_has_address CHECK (NOT enabled OR pickup_address IS NOT NULL),
    CONSTRAINT delivery_settings_enabled_has_payment CHECK (NOT enabled OR pay_pix OR pay_card OR pay_cash)
);

-- Os horários da semana, no relógio do restaurante. Fechar antes de abrir passa da meia-noite.
CREATE TABLE delivery_hours (
    id               UUID     PRIMARY KEY,
    establishment_id UUID     NOT NULL REFERENCES establishment (id),
    day_of_week      SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    opens            TIME     NOT NULL,
    closes           TIME     NOT NULL,
    CONSTRAINT delivery_hours_not_empty CHECK (opens <> closes)
);
CREATE INDEX delivery_hours_establishment_id_idx ON delivery_hours (establishment_id);
