package br.com.cardapio.domain.delivery.model;

/** Como o cliente recebe o pedido (ADR 0016): o restaurante entrega, ou o cliente busca no balcão. */
public enum DeliveryKind {
    PICKUP,
    DELIVERY
}
