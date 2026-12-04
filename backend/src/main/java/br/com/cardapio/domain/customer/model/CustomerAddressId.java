package br.com.cardapio.domain.customer.model;

import java.util.Objects;
import java.util.UUID;

public record CustomerAddressId(UUID value) {

    public CustomerAddressId {
        Objects.requireNonNull(value, "id do endereço é obrigatório");
    }

    public static CustomerAddressId newId() {
        return new CustomerAddressId(UUID.randomUUID());
    }
}
