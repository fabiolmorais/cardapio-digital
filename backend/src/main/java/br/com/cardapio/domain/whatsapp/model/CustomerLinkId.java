package br.com.cardapio.domain.whatsapp.model;

import java.util.Objects;
import java.util.UUID;

public record CustomerLinkId(UUID value) {

    public CustomerLinkId {
        Objects.requireNonNull(value);
    }

    public static CustomerLinkId newId() {
        return new CustomerLinkId(UUID.randomUUID());
    }
}
