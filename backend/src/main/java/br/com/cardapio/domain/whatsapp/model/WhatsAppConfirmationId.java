package br.com.cardapio.domain.whatsapp.model;

import java.util.Objects;
import java.util.UUID;

public record WhatsAppConfirmationId(UUID value) {

    public WhatsAppConfirmationId {
        Objects.requireNonNull(value);
    }

    public static WhatsAppConfirmationId newId() {
        return new WhatsAppConfirmationId(UUID.randomUUID());
    }
}
