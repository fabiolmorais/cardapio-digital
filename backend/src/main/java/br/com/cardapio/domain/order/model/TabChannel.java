package br.com.cardapio.domain.order.model;

/**
 * Por onde a comanda chegou (ADR 0016): a mesa do salão, o balcão, o delivery ou a retirada. Cada
 * pedido de delivery ou de retirada é uma comanda com um pedido, no lugar Delivery ou Retirada.
 */
public enum TabChannel {
    TABLE,
    COUNTER,
    DELIVERY,
    PICKUP;

    /** Delivery ou retirada: o cliente não está no salão. */
    public boolean isOffPremises() {
        return this == DELIVERY || this == PICKUP;
    }
}
