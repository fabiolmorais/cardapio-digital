package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.time.Instant;
import java.util.Objects;

/**
 * O cliente do delivery (ADR 0016, seção 3). É do restaurante: o mesmo telefone em dois restaurantes
 * são dois clientes, e um restaurante nunca vê o outro.
 *
 * @param name       como o restaurante chama o cliente no balcão e nas mensagens
 * @param lastSeenAt a última vez que o cliente se identificou ou pediu (a anonimização depois de 24 meses)
 */
public record Customer(
        CustomerId id,
        EstablishmentId establishmentId,
        PhoneNumber phone,
        String name,
        Instant createdAt,
        Instant lastSeenAt
) {

    public static final int NAME_MAX = 40;

    public Customer {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(phone);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(lastSeenAt);
        name = normalizeName(name);
    }

    /** O nome como o cliente escreveu, sem espaços sobrando; obrigatório, até {@link #NAME_MAX} letras. */
    public static String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidValueException("Diga o seu nome, para o restaurante chamar você na retirada");
        }
        String clean = name.strip().replaceAll("\\s+", " ");
        if (clean.length() > NAME_MAX) {
            throw new InvalidValueException("O nome vai até " + NAME_MAX + " letras");
        }
        return clean;
    }

    public static Customer register(EstablishmentId establishmentId, PhoneNumber phone, String name, Instant now) {
        return new Customer(CustomerId.newId(), establishmentId, phone, name, now, now);
    }

    /** O cliente se identificou de novo: o nome é o que ele acabou de informar. */
    public Customer seen(String newName, Instant now) {
        return new Customer(id, establishmentId, phone, newName, createdAt, now);
    }

    /** O telefone para mostrar na tela: só os 4 últimos números ("(11) •••••-4321"). */
    public String maskedPhone() {
        String digits = phone.value();
        String hidden = "•".repeat(digits.length() - 6);
        return "(" + digits.substring(0, 2) + ") " + hidden + "-" + digits.substring(digits.length() - 4);
    }
}
