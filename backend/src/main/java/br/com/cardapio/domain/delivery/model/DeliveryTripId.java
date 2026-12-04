package br.com.cardapio.domain.delivery.model;

import java.util.Objects;
import java.util.UUID;

public record DeliveryTripId(UUID value) {

    public DeliveryTripId {
        Objects.requireNonNull(value, "id da viagem é obrigatório");
    }

    public static DeliveryTripId newId() {
        return new DeliveryTripId(UUID.randomUUID());
    }
}
