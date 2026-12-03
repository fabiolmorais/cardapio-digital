-- O canal da comanda e os lugares do delivery (ADR 0016, seção 1; RF46, D1.2).

-- A comanda ganha o canal: mesa, balcão, delivery ou retirada. O at_counter deixa de ser lido pelo
-- código e sai numa migração posterior; até lá, fica com o padrão (false) nas comandas novas.
ALTER TABLE tab
    ADD COLUMN channel VARCHAR(10) NOT NULL DEFAULT 'TABLE'
        CHECK (channel IN ('TABLE', 'COUNTER', 'DELIVERY', 'PICKUP'));
UPDATE tab SET channel = 'COUNTER' WHERE at_counter;

ALTER TABLE tab
    DROP CONSTRAINT tab_counter_has_name,
    ADD CONSTRAINT tab_counter_has_name CHECK (channel <> 'COUNTER' OR customer_name IS NOT NULL);

-- "Uma comanda aberta por lugar" vale só na mesa: o balcão, o delivery e a retirada têm várias.
DROP INDEX tab_one_open_per_table_uq;
CREATE UNIQUE INDEX tab_one_open_per_table_uq ON tab (table_id)
    WHERE status IN ('OPEN', 'CLOSING') AND channel = 'TABLE';

DROP INDEX tab_open_counter_idx;
CREATE INDEX tab_open_counter_idx ON tab (establishment_id, table_id)
    WHERE status IN ('OPEN', 'CLOSING') AND channel = 'COUNTER';

-- O setor Delivery é criado pelo sistema quando o restaurante liga o delivery: não aparece na
-- lista de setores nem conta no limite do plano, mas aparece em "Vendas por setor".
ALTER TABLE sector
    ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'FLOOR' CHECK (kind IN ('FLOOR', 'DELIVERY'));
CREATE UNIQUE INDEX sector_one_delivery_uq ON sector (establishment_id) WHERE kind = 'DELIVERY';
-- Um setor do salão chamado "Delivery" não impede o setor do sistema (e vice-versa).
DROP INDEX sector_name_uq;
CREATE UNIQUE INDEX sector_name_uq ON sector (establishment_id, lower(name)) WHERE active AND kind = 'FLOOR';

-- O delivery e a retirada são lugares do restaurante, como o balcão: sem QR Code, com várias
-- comandas, fora de Mesas e QR Codes e do limite de mesas. Um de cada por restaurante.
ALTER TABLE dining_table
    DROP CONSTRAINT dining_table_kind_check,
    ADD CONSTRAINT dining_table_kind_check CHECK (kind IN ('TABLE', 'COUNTER', 'DELIVERY', 'PICKUP'));
CREATE UNIQUE INDEX dining_table_one_off_premises_uq ON dining_table (establishment_id, kind)
    WHERE kind IN ('DELIVERY', 'PICKUP');
DROP INDEX dining_table_label_uq;
CREATE UNIQUE INDEX dining_table_label_uq ON dining_table (establishment_id, lower(label))
    WHERE kind IN ('TABLE', 'COUNTER');

-- O que não viaja bem fica fora do cardápio de delivery (o salão continua vendendo).
ALTER TABLE product
    ADD COLUMN available_for_delivery BOOLEAN NOT NULL DEFAULT TRUE;
