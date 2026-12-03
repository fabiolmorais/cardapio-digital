package br.com.cardapio.domain.customer.model;

import java.util.Objects;
import java.util.UUID;

public record CustomerId(UUID value) {

    public CustomerId {
        Objects.requireNonNull(value, "id do cliente é obrigatório");
    }

    public static CustomerId newId() {
        return new CustomerId(UUID.randomUUID());
    }
}
