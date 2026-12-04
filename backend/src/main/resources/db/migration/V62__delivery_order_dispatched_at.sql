-- A saída para a entrega (ADR 0016, seção 2; D2.3): quando o pedido saiu com o motoboy. O "entregue"
-- usa o finished_at, como o "retirado".
ALTER TABLE delivery_order
    ADD COLUMN dispatched_at TIMESTAMPTZ,
    ADD CONSTRAINT delivery_order_dispatched_only_delivery CHECK (dispatched_at IS NULL OR kind = 'DELIVERY');
