package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Confirmar pelo WhatsApp" (ADR 0016, seção 3; desenho "Delivery · Confirmar o telefone"): quem abriu o
 * cardápio direto manda, do próprio celular, a mensagem pronta "Confirmar meu pedido no Sakura Sushi ·
 * código 4821". A prova é a mensagem chegar daquele número; o código só liga a mensagem a esta tela.
 * Não custa nada: a mensagem do cliente é grátis e abre a janela de 24 horas para os avisos.
 *
 * <p>A tela que pediu espera com o seu segredo (o poll token): confirmada a mensagem, só ela abre a
 * sessão do celular, uma vez.
 */
public record WhatsAppConfirmation(
        WhatsAppConfirmationId id,
        EstablishmentId establishmentId,
        PhoneNumber phone,
        String name,
        TokenHash codeHash,
        TokenHash pollTokenHash,
        Instant createdAt,
        Instant expiresAt,
        Instant confirmedAt,
        Instant claimedAt
) {

    public static final int CODE_LENGTH = 4;
    public static final Duration LIFETIME = Duration.ofMinutes(10);
    /** Pedidos de confirmação para o mesmo celular dentro de {@link #WINDOW}. */
    public static final int MAX_PER_WINDOW = 5;
    public static final Duration WINDOW = Duration.ofMinutes(30);

    /** O código na mensagem: "código 4821" (com ou sem acento, em qualquer lugar do texto). */
    private static final Pattern CODE = Pattern.compile("c[oó]digo\\D{0,3}(\\d{" + CODE_LENGTH + "})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public WhatsAppConfirmation {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(phone);
        Objects.requireNonNull(codeHash);
        Objects.requireNonNull(pollTokenHash);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(expiresAt);
        name = Customer.normalizeName(name);
    }

    public static WhatsAppConfirmation start(EstablishmentId establishmentId, PhoneNumber phone, String name,
                                             String code, TokenHash pollTokenHash, Instant now) {
        return new WhatsAppConfirmation(WhatsAppConfirmationId.newId(), establishmentId, phone, name,
                TokenHash.of(code), pollTokenHash, now, now.plus(LIFETIME), null, null);
    }

    /** A mensagem pronta que o cliente manda. */
    public static String message(String restaurantName, String code) {
        return "Confirmar meu pedido no " + restaurantName + " · código " + code;
    }

    /** O código de uma mensagem recebida, se ela tiver um. */
    public static Optional<String> codeIn(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = CODE.matcher(text);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    /** Ainda espera a mensagem: no prazo e sem ter chegado. */
    public boolean isOpenAt(Instant now) {
        return confirmedAt == null && now.isBefore(expiresAt);
    }

    public boolean matches(String code) {
        return code != null && TokenHash.of(code).equals(codeHash);
    }

    public WhatsAppConfirmation confirm(Instant now) {
        return new WhatsAppConfirmation(id, establishmentId, phone, name, codeHash, pollTokenHash, createdAt,
                expiresAt, now, claimedAt);
    }

    /** A mensagem chegou e a tela ainda não abriu a sessão (a sessão abre uma vez só). */
    public boolean isClaimable() {
        return confirmedAt != null && claimedAt == null;
    }

    public WhatsAppConfirmation claim(Instant now) {
        return new WhatsAppConfirmation(id, establishmentId, phone, name, codeHash, pollTokenHash, createdAt,
                expiresAt, confirmedAt, now);
    }
}
