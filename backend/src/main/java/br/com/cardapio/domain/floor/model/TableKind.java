package br.com.cardapio.domain.floor.model;

/**
 * O tipo do lugar do restaurante: a mesa, com QR Code e uma comanda aberta por vez (ADR 0015); o
 * balcão, sem QR Code, com várias comandas (uma por cliente); e o delivery e a retirada (ADR 0016),
 * criados pelo sistema quando o delivery liga, com uma comanda por pedido.
 */
public enum TableKind {
    TABLE,
    COUNTER,
    DELIVERY,
    PICKUP;

    public boolean isCounter() {
        return this == COUNTER;
    }

    /** Só a mesa tem QR Code, página pública e "uma comanda por vez". */
    public boolean isTable() {
        return this == TABLE;
    }

    /** Delivery ou retirada: fora de Mesas e QR Codes, do mapa do salão e do pedido do garçom. */
    public boolean isOffPremises() {
        return this == DELIVERY || this == PICKUP;
    }
}
