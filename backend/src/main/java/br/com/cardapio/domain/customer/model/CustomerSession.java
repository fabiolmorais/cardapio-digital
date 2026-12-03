package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * O celular identificado do cliente (ADR 0016, seção 3): uma sessão longa, num cookie HttpOnly,
 * para não confirmar de novo a cada pedido. O banco guarda só o hash do token.
 */
public record CustomerSession(
        CustomerSessionId id,
        EstablishmentId establishmentId,
        CustomerId customerId,
        TokenHash tokenHash,
        Instant createdAt,
        Instant expiresAt
) {

    public static final Duration LIFETIME = Duration.ofDays(90);

    public CustomerSession {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(customerId);
        Objects.requireNonNull(tokenHash);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(expiresAt);
    }

    public static CustomerSession start(Customer customer, TokenHash tokenHash, Instant now) {
        return new CustomerSession(CustomerSessionId.newId(), customer.establishmentId(), customer.id(), tokenHash,
                now, now.plus(LIFETIME));
    }

    public boolean isValidAt(Instant now) {
        return now.isBefore(expiresAt);
    }
}
