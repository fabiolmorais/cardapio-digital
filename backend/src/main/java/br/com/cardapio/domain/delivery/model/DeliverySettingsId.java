package br.com.cardapio.domain.delivery.model;

import java.util.Objects;
import java.util.UUID;

public record DeliverySettingsId(UUID value) {

    public DeliverySettingsId {
        Objects.requireNonNull(value, "id das configurações do delivery é obrigatório");
    }

    public static DeliverySettingsId newId() {
        return new DeliverySettingsId(UUID.randomUUID());
    }
}
