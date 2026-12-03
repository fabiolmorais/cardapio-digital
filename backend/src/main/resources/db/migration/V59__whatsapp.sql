-- O WhatsApp do restaurante (ADR 0016, seções 3 e 11; RF46, D1.4).

-- O número conectado (pela Cloud API da Meta) e a resposta automática. Uma linha por restaurante;
-- sem linha, nada conectado e a resposta automática ligada com o texto padrão. O mesmo número não
-- serve a dois restaurantes: é por ele que o aviso da Meta diz de quem é a mensagem.
CREATE TABLE whatsapp_account (
    id               UUID         PRIMARY KEY,
    establishment_id UUID         NOT NULL REFERENCES establishment (id),
    phone_number_id  VARCHAR(40),
    display_phone    VARCHAR(11),
    connected_at     TIMESTAMPTZ,
    auto_reply       BOOLEAN      NOT NULL,
    reply_text       VARCHAR(600),
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT whatsapp_account_establishment_uq UNIQUE (establishment_id),
    CONSTRAINT whatsapp_account_connected CHECK (num_nonnulls(phone_number_id, display_phone, connected_at) IN (0, 3))
);
CREATE UNIQUE INDEX whatsapp_account_phone_number_uq ON whatsapp_account (phone_number_id)
    WHERE phone_number_id IS NOT NULL;

-- A conversa com cada celular: quando o cliente escreveu (a janela de 24 horas), quando a resposta
-- automática saiu e quando a equipe respondeu pelo app (a resposta automática fica quieta 12 horas).
-- Sem o texto das mensagens: só os horários.
CREATE TABLE whatsapp_conversation (
    id                  UUID        PRIMARY KEY,
    establishment_id    UUID        NOT NULL REFERENCES establishment (id),
    phone               VARCHAR(11) NOT NULL,
    last_inbound_at     TIMESTAMPTZ,
    last_auto_reply_at  TIMESTAMPTZ,
    last_staff_reply_at TIMESTAMPTZ,
    CONSTRAINT whatsapp_conversation_phone_uq UNIQUE (establishment_id, phone)
);

-- O link de uso único da resposta automática: quem abre já está identificado, sem código (12 horas).
CREATE TABLE customer_link (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    phone            VARCHAR(11) NOT NULL,
    name             VARCHAR(40) NOT NULL,
    token_hash       VARCHAR(64) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    expires_at       TIMESTAMPTZ NOT NULL,
    used_at          TIMESTAMPTZ,
    CONSTRAINT customer_link_token_hash_uq UNIQUE (token_hash)
);
CREATE INDEX customer_link_establishment_id_idx ON customer_link (establishment_id);

-- "Confirmar pelo WhatsApp": o cliente manda a mensagem pronta com o código, do próprio celular. A
-- tela que pediu fica perguntando com o seu segredo (poll_token_hash) até a mensagem chegar.
CREATE TABLE whatsapp_confirmation (
    id               UUID        PRIMARY KEY,
    establishment_id UUID        NOT NULL REFERENCES establishment (id),
    phone            VARCHAR(11) NOT NULL,
    name             VARCHAR(40) NOT NULL,
    code_hash        VARCHAR(64) NOT NULL,
    poll_token_hash  VARCHAR(64) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    expires_at       TIMESTAMPTZ NOT NULL,
    confirmed_at     TIMESTAMPTZ,
    claimed_at       TIMESTAMPTZ,
    CONSTRAINT whatsapp_confirmation_poll_token_uq UNIQUE (poll_token_hash)
);
CREATE INDEX whatsapp_confirmation_establishment_id_idx ON whatsapp_confirmation (establishment_id);
CREATE INDEX whatsapp_confirmation_phone_idx ON whatsapp_confirmation (establishment_id, phone, created_at);
