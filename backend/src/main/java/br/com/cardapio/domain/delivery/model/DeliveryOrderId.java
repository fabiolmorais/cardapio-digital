package br.com.cardapio.domain.delivery.model;

import java.util.Objects;
import java.util.UUID;

public record DeliveryOrderId(UUID value) {

    public DeliveryOrderId {
        Objects.requireNonNull(value, "id do pedido de delivery é obrigatório");
    }

    public static DeliveryOrderId newId() {
        return new DeliveryOrderId(UUID.randomUUID());
    }
}
