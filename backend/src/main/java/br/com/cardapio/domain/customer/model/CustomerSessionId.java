package br.com.cardapio.domain.customer.model;

import java.util.Objects;
import java.util.UUID;

public record CustomerSessionId(UUID value) {

    public CustomerSessionId {
        Objects.requireNonNull(value, "id da sessão do cliente é obrigatório");
    }

    public static CustomerSessionId newId() {
        return new CustomerSessionId(UUID.randomUUID());
    }
}
