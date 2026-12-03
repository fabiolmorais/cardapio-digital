package br.com.cardapio.domain.customer.model;

import java.util.Objects;
import java.util.UUID;

public record PhoneVerificationId(UUID value) {

    public PhoneVerificationId {
        Objects.requireNonNull(value, "id da confirmação do celular é obrigatório");
    }

    public static PhoneVerificationId newId() {
        return new PhoneVerificationId(UUID.randomUUID());
    }
}
