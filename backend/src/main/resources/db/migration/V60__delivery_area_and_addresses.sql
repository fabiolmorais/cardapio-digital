-- A entrega (ADR 0016, seções 4 e 5; RF46, D2.1): de onde o motoboy sai, as faixas de taxa e os
-- endereços dos clientes.

-- Uma linha por restaurante; sem linha, só retirada. O ponto de saída é o que o dono confirmou no mapa.
CREATE TABLE delivery_area (
    id               UUID             PRIMARY KEY,
    establishment_id UUID             NOT NULL REFERENCES establishment (id),
    delivers         BOOLEAN          NOT NULL,
    origin_latitude  DOUBLE PRECISION CHECK (origin_latitude BETWEEN -90 AND 90),
    origin_longitude DOUBLE PRECISION CHECK (origin_longitude BETWEEN -180 AND 180),
    updated_at       TIMESTAMPTZ      NOT NULL,
    CONSTRAINT delivery_area_establishment_uq UNIQUE (establishment_id),
    CONSTRAINT delivery_area_origin_pair CHECK ((origin_latitude IS NULL) = (origin_longitude IS NULL)),
    CONSTRAINT delivery_area_delivers_has_origin CHECK (NOT delivers OR origin_latitude IS NOT NULL)
);

-- As faixas pela distância da rota: até tantos metros, tanto de taxa. Fora da última, não entrega.
CREATE TABLE delivery_fee_band (
    id               UUID    PRIMARY KEY,
    establishment_id UUID    NOT NULL REFERENCES establishment (id),
    up_to_meters     INTEGER NOT NULL CHECK (up_to_meters BETWEEN 100 AND 50000),
    fee_cents        BIGINT  NOT NULL CHECK (fee_cents BETWEEN 0 AND 20000),
    CONSTRAINT delivery_fee_band_distance_uq UNIQUE (establishment_id, up_to_meters)
);

-- Os endereços salvos do cliente. O pino (o ponto confirmado no mapa) sai depois de 30 dias, com a
-- distância, pelos termos do Google; o endereço escrito fica, para o cliente só confirmar o pino de novo.
-- Removido pelo cliente, fica inativo e sem o pino (os pedidos têm a cópia do endereço).
CREATE TABLE customer_address (
    id               UUID             PRIMARY KEY,
    establishment_id UUID             NOT NULL REFERENCES establishment (id),
    customer_id      UUID             NOT NULL REFERENCES customer (id),
    postal_code      VARCHAR(8)       NOT NULL,
    street           VARCHAR(120)     NOT NULL,
    number           VARCHAR(10)      NOT NULL,
    complement       VARCHAR(60),
    neighborhood     VARCHAR(80)      NOT NULL,
    city             VARCHAR(80)      NOT NULL,
    state            VARCHAR(2)       NOT NULL,
    reference        VARCHAR(100),
    latitude         DOUBLE PRECISION CHECK (latitude BETWEEN -90 AND 90),
    longitude        DOUBLE PRECISION CHECK (longitude BETWEEN -180 AND 180),
    pin_confirmed_at TIMESTAMPTZ,
    route_distance_m INTEGER          CHECK (route_distance_m >= 0),
    active           BOOLEAN          NOT NULL,
    created_at       TIMESTAMPTZ      NOT NULL,
    last_used_at     TIMESTAMPTZ      NOT NULL,
    CONSTRAINT customer_address_pin_together
        CHECK ((latitude IS NULL) = (longitude IS NULL) AND (latitude IS NULL) = (pin_confirmed_at IS NULL)),
    CONSTRAINT customer_address_distance_needs_pin CHECK (route_distance_m IS NULL OR latitude IS NOT NULL)
);
CREATE INDEX customer_address_establishment_id_idx ON customer_address (establishment_id);
CREATE INDEX customer_address_customer_id_idx ON customer_address (customer_id, last_used_at);
-- A tarefa de retenção procura os pinos vencidos.
CREATE INDEX customer_address_pin_confirmed_at_idx ON customer_address (pin_confirmed_at)
    WHERE pin_confirmed_at IS NOT NULL;
