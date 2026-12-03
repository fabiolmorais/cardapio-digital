package br.com.cardapio.domain.whatsapp.model;

import java.util.Objects;
import java.util.UUID;

public record WhatsAppAccountId(UUID value) {

    public WhatsAppAccountId {
        Objects.requireNonNull(value);
    }

    public static WhatsAppAccountId newId() {
        return new WhatsAppAccountId(UUID.randomUUID());
    }
}
