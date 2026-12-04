-- O pedido de entrega (ADR 0016, seções 2, 4 e 5; RF46, D2.2): o pedido mínimo e as formas de pagamento
-- na entrega, e no pedido a cópia do endereço, a distância e a taxa.

-- O pedido mínimo vale só na entrega (a retirada não tem). As formas de pagamento na entrega são à
-- parte das da retirada: muitos restaurantes não mandam a maquininha com o motoboy.
ALTER TABLE delivery_area
    ADD COLUMN minimum_order_cents BIGINT  NOT NULL DEFAULT 0 CHECK (minimum_order_cents BETWEEN 0 AND 100000),
    ADD COLUMN pay_pix             BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN pay_card            BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN pay_cash            BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT delivery_area_delivers_has_payment CHECK (NOT delivers OR pay_pix OR pay_card OR pay_cash);

-- No pedido de entrega, a cópia do endereço daquela hora: o cliente pode mudar ou apagar o endereço
-- salvo depois, e o pedido continua dizendo para onde foi. O ponto sai em 30 dias, como o pino
-- (termos do Google); o texto fica, como o resto do pedido. Na anonimização (LGPD), o texto vira um
-- texto fixo e a ligação com o endereço salvo sai (o endereço salvo é apagado).
ALTER TABLE delivery_order
    ADD COLUMN delivery_fee_cents  BIGINT           NOT NULL DEFAULT 0 CHECK (delivery_fee_cents >= 0),
    ADD COLUMN customer_address_id UUID             REFERENCES customer_address (id),
    ADD COLUMN address_text        VARCHAR(300),
    ADD COLUMN address_reference   VARCHAR(100),
    ADD COLUMN latitude            DOUBLE PRECISION CHECK (latitude BETWEEN -90 AND 90),
    ADD COLUMN longitude           DOUBLE PRECISION CHECK (longitude BETWEEN -180 AND 180),
    ADD COLUMN distance_m          INTEGER          CHECK (distance_m >= 0),
    ADD CONSTRAINT delivery_order_point_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    ADD CONSTRAINT delivery_order_delivery_has_address
        CHECK (kind <> 'DELIVERY' OR (address_text IS NOT NULL AND distance_m IS NOT NULL)),
    ADD CONSTRAINT delivery_order_pickup_has_no_address
        CHECK (kind <> 'PICKUP' OR (address_text IS NULL AND latitude IS NULL AND delivery_fee_cents = 0));
CREATE INDEX delivery_order_customer_address_id_idx ON delivery_order (customer_address_id);
-- A tarefa de retenção procura os pontos dos pedidos com mais de 30 dias.
CREATE INDEX delivery_order_point_placed_at_idx ON delivery_order (placed_at) WHERE latitude IS NOT NULL;
