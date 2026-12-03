package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * O link do cardápio que a resposta automática manda (ADR 0016, seção 3): ligado ao celular que
 * escreveu, de uso único e por 12 horas. Quem abre já está identificado, sem código: quem recebeu a
 * mensagem naquele WhatsApp é o dono do número. O banco guarda só o hash do token.
 *
 * @param name o nome do perfil do WhatsApp, para o cliente novo
 */
public record CustomerLink(
        CustomerLinkId id,
        EstablishmentId establishmentId,
        PhoneNumber phone,
        String name,
        TokenHash tokenHash,
        Instant createdAt,
        Instant expiresAt,
        Instant usedAt
) {

    public static final Duration LIFETIME = Duration.ofHours(12);
    /** Sem nome no perfil do WhatsApp: o restaurante vê este, e o cliente troca no próximo código. */
    public static final String UNNAMED = "Cliente do WhatsApp";

    public CustomerLink {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(phone);
        Objects.requireNonNull(tokenHash);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(expiresAt);
        name = Customer.normalizeName(name);
    }

    public static CustomerLink issue(EstablishmentId establishmentId, PhoneNumber phone, String profileName,
                                     TokenHash tokenHash, Instant now) {
        return new CustomerLink(CustomerLinkId.newId(), establishmentId, phone, nameFromProfile(profileName),
                tokenHash, now, now.plus(LIFETIME), null);
    }

    /** O nome do perfil, limpo e cortado no tamanho do nome do cliente; vazio, {@link #UNNAMED}. */
    static String nameFromProfile(String profileName) {
        if (profileName == null || profileName.isBlank()) {
            return UNNAMED;
        }
        String clean = profileName.strip().replaceAll("\\s+", " ");
        return clean.length() > Customer.NAME_MAX ? clean.substring(0, Customer.NAME_MAX).strip() : clean;
    }

    public boolean isUsableAt(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    public CustomerLink use(Instant now) {
        return new CustomerLink(id, establishmentId, phone, name, tokenHash, createdAt, expiresAt, now);
    }
}
