-- A viagem do entregador (ADR 0016, seção 6; RF47, etapa D3.2): os pedidos de entrega prontos que um
-- entregador leva juntos, na ordem das paradas. A equipe monta no painel e todos saem de uma vez; a
-- viagem termina quando a última parada termina.
CREATE TABLE delivery_trip (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    courier_id       UUID        NOT NULL REFERENCES membership (id),
    assembled_by     UUID        NOT NULL REFERENCES app_user (id),
    status           VARCHAR(20) NOT NULL CHECK (status IN ('OUT', 'FINISHED')),
    dispatched_at    TIMESTAMPTZ NOT NULL,
    finished_at      TIMESTAMPTZ,
    CONSTRAINT delivery_trip_finished_ck CHECK ((status = 'FINISHED') = (finished_at IS NOT NULL))
);
CREATE INDEX delivery_trip_establishment_id_idx ON delivery_trip (establishment_id);
CREATE INDEX delivery_trip_courier_id_idx ON delivery_trip (courier_id);
CREATE INDEX delivery_trip_assembled_by_idx ON delivery_trip (assembled_by);
-- Um entregador está em uma viagem por vez: dois aparelhos montando juntas, vale a primeira.
CREATE UNIQUE INDEX delivery_trip_one_out_per_courier_uq ON delivery_trip (courier_id) WHERE status = 'OUT';

-- As paradas, na ordem. Um pedido entra numa viagem só.
CREATE TABLE delivery_trip_stop (
    trip_id           UUID     NOT NULL REFERENCES delivery_trip (id),
    delivery_order_id UUID     NOT NULL REFERENCES delivery_order (id),
    establishment_id  UUID     NOT NULL REFERENCES establishment (id),
    position          SMALLINT NOT NULL CHECK (position >= 1),
    PRIMARY KEY (trip_id, position),
    CONSTRAINT delivery_trip_stop_order_uq UNIQUE (delivery_order_id)
);
CREATE INDEX delivery_trip_stop_establishment_id_idx ON delivery_trip_stop (establishment_id);
