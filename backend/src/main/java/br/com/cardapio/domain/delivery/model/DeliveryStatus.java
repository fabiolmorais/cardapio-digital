package br.com.cardapio.domain.delivery.model;

/**
 * O caminho do pedido (ADR 0016, seção 2).
 * Entrega: recebido → aceito → pronto → saiu para entrega → entregue.
 * Retirada: recebido → aceito → pronto → retirado.
 * Antes de aceitar, o restaurante pode recusar; depois, cancelar.
 */
public enum DeliveryStatus {
    RECEIVED,
    ACCEPTED,
    READY,
    OUT_FOR_DELIVERY,
    DELIVERED,
    PICKED_UP,
    REFUSED,
    CANCELED;

    /** O pedido chegou ao fim: entregue, retirado, recusado ou cancelado. */
    public boolean isFinished() {
        return this == DELIVERED || this == PICKED_UP || this == REFUSED || this == CANCELED;
    }
}
