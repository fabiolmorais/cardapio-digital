package br.com.cardapio.domain.delivery.model;

import java.util.Objects;
import java.util.UUID;

public record DeliveryAreaId(UUID value) {

    public DeliveryAreaId {
        Objects.requireNonNull(value, "id da área de entrega é obrigatório");
    }

    public static DeliveryAreaId newId() {
        return new DeliveryAreaId(UUID.randomUUID());
    }
}
