-- O cliente do delivery e o pedido de retirada (ADR 0016, seções 2 e 3; RF46, D1.2).

-- O cliente é do restaurante: o mesmo telefone em dois restaurantes são dois clientes. O telefone
-- fica vazio quando o cliente é anonimizado (LGPD), e por isso o único é só entre os preenchidos.
CREATE TABLE customer (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    phone            VARCHAR(11),
    name             VARCHAR(40) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    last_seen_at     TIMESTAMPTZ NOT NULL
);
CREATE INDEX customer_establishment_id_idx ON customer (establishment_id);
CREATE UNIQUE INDEX customer_phone_uq ON customer (establishment_id, phone) WHERE phone IS NOT NULL;

-- O celular identificado: o cookie guarda o token, o banco guarda só o hash (90 dias).
CREATE TABLE customer_session (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    customer_id      UUID        NOT NULL REFERENCES customer (id),
    token_hash       VARCHAR(64) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    expires_at       TIMESTAMPTZ NOT NULL,
    CONSTRAINT customer_session_token_hash_uq UNIQUE (token_hash)
);
CREATE INDEX customer_session_establishment_id_idx ON customer_session (establishment_id);
CREATE INDEX customer_session_customer_id_idx ON customer_session (customer_id);

-- O código para confirmar o celular: só o hash, 10 minutos, poucas tentativas. O nome vem junto,
-- para criar o cliente quando o código for confirmado.
CREATE TABLE phone_verification (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    phone            VARCHAR(11) NOT NULL,
    name             VARCHAR(40) NOT NULL,
    code_hash        VARCHAR(64) NOT NULL,
    attempts         INT         NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL,
    expires_at       TIMESTAMPTZ NOT NULL,
    confirmed_at     TIMESTAMPTZ
);
CREATE INDEX phone_verification_establishment_id_idx ON phone_verification (establishment_id);
CREATE INDEX phone_verification_phone_idx ON phone_verification (establishment_id, phone, created_at);

-- O pedido ganha a terceira origem: o cliente do delivery (além do celular da mesa e da equipe).
ALTER TABLE customer_order
    ADD COLUMN customer_id UUID REFERENCES customer (id),
    DROP CONSTRAINT customer_order_one_origin,
    ADD CONSTRAINT customer_order_one_origin CHECK (num_nonnulls(session_id, placed_by, customer_id) = 1);
CREATE INDEX customer_order_customer_id_idx ON customer_order (customer_id);

-- O pedido de delivery ou de retirada: uma linha por comanda, com o caminho do pedido. O token
-- abre a página pública do pedido (/p/{token}).
CREATE TABLE delivery_order (
    id               UUID         PRIMARY KEY,
    establishment_id UUID         NOT NULL REFERENCES establishment (id),
    tab_id           UUID         NOT NULL REFERENCES tab (id),
    order_id         UUID         NOT NULL REFERENCES customer_order (id),
    customer_id      UUID         NOT NULL REFERENCES customer (id),
    kind             VARCHAR(10)  NOT NULL CHECK (kind IN ('PICKUP', 'DELIVERY')),
    status           VARCHAR(20)  NOT NULL CHECK (status IN ('RECEIVED', 'ACCEPTED', 'READY', 'OUT_FOR_DELIVERY',
                                                            'DELIVERED', 'PICKED_UP', 'REFUSED', 'CANCELED')),
    public_token     VARCHAR(64)  NOT NULL,
    payment_method   VARCHAR(10)  NOT NULL CHECK (payment_method IN ('PIX', 'CARD', 'CASH')),
    change_for_cents BIGINT,
    total_cents      BIGINT       NOT NULL,
    prep_minutes     INT          NOT NULL,
    placed_at        TIMESTAMPTZ  NOT NULL,
    accepted_at      TIMESTAMPTZ,
    ready_at         TIMESTAMPTZ,
    finished_at      TIMESTAMPTZ,
    refused_at       TIMESTAMPTZ,
    canceled_at      TIMESTAMPTZ,
    refusal_reason   VARCHAR(200),
    CONSTRAINT delivery_order_tab_uq UNIQUE (tab_id),
    CONSTRAINT delivery_order_order_uq UNIQUE (order_id),
    CONSTRAINT delivery_order_public_token_uq UNIQUE (public_token),
    CONSTRAINT delivery_order_change_only_cash CHECK (change_for_cents IS NULL OR payment_method = 'CASH')
);
CREATE INDEX delivery_order_establishment_id_idx ON delivery_order (establishment_id, placed_at);
CREATE INDEX delivery_order_customer_id_idx ON delivery_order (customer_id);
