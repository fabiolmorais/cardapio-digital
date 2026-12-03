package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * O código para confirmar o celular de quem abriu o link do delivery direto (ADR 0016, seção 3):
 * 6 números, válido por 10 minutos, com poucas tentativas. O banco guarda só o hash do código.
 *
 * @param name        o nome que o cliente informou junto com o celular
 * @param attempts    quantas vezes um código errado foi digitado
 * @param confirmedAt null enquanto não foi usado; usado, não vale de novo
 */
public record PhoneVerification(
        PhoneVerificationId id,
        EstablishmentId establishmentId,
        PhoneNumber phone,
        String name,
        TokenHash codeHash,
        int attempts,
        Instant createdAt,
        Instant expiresAt,
        Instant confirmedAt
) {

    public static final int CODE_LENGTH = 6;
    public static final Duration LIFETIME = Duration.ofMinutes(10);
    public static final int MAX_ATTEMPTS = 5;
    /** Códigos para o mesmo celular dentro de {@link #WINDOW}: cada código é uma mensagem paga. */
    public static final int MAX_PER_WINDOW = 3;
    public static final Duration WINDOW = Duration.ofMinutes(30);

    public PhoneVerification {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(phone);
        Objects.requireNonNull(codeHash);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(expiresAt);
        name = Customer.normalizeName(name);
    }

    public static PhoneVerification start(EstablishmentId establishmentId, PhoneNumber phone, String name,
                                          TokenHash codeHash, Instant now) {
        return new PhoneVerification(PhoneVerificationId.newId(), establishmentId, phone, name, codeHash, 0, now,
                now.plus(LIFETIME), null);
    }

    /** Ainda aceita uma tentativa: dentro do prazo, sem ter sido usado e sem passar das tentativas. */
    public boolean isOpenAt(Instant now) {
        return confirmedAt == null && now.isBefore(expiresAt) && attempts < MAX_ATTEMPTS;
    }

    /** Confere o código digitado. Errado, conta uma tentativa; certo, fica usado. */
    public PhoneVerification check(String typedCode, Instant now) {
        if (!isOpenAt(now)) {
            return this;
        }
        boolean right = typedCode != null && TokenHash.of(typedCode.strip()).equals(codeHash);
        return right
                ? new PhoneVerification(id, establishmentId, phone, name, codeHash, attempts, createdAt, expiresAt, now)
                : new PhoneVerification(id, establishmentId, phone, name, codeHash, attempts + 1, createdAt, expiresAt,
                        null);
    }

    public boolean isConfirmed() {
        return confirmedAt != null;
    }
}
