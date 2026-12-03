package br.com.cardapio.domain.whatsapp.model;

import java.util.Objects;
import java.util.UUID;

public record WhatsAppConversationId(UUID value) {

    public WhatsAppConversationId {
        Objects.requireNonNull(value);
    }

    public static WhatsAppConversationId newId() {
        return new WhatsAppConversationId(UUID.randomUUID());
    }
}
