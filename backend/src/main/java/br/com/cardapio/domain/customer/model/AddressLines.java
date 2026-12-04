package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PostalCode;

import java.util.Objects;
import java.util.Set;

/**
 * O endereço escrito, como o cliente confirmou (ADR 0016, seção 5): a rua, o bairro, a cidade e o
 * estado vêm do CEP e podem ser corrigidos; o número e o complemento, o cliente completa. O ponto de
 * referência ajuda o motoboy ("portão azul").
 */
public record AddressLines(
        PostalCode postalCode,
        String street,
        String number,
        String complement,
        String neighborhood,
        String city,
        String state,
        String reference
) {

    public static final int STREET_MAX = 120;
    public static final int NUMBER_MAX = 10;
    public static final int COMPLEMENT_MAX = 60;
    public static final int NEIGHBORHOOD_MAX = 80;
    public static final int CITY_MAX = 80;
    public static final int REFERENCE_MAX = 100;
    private static final Set<String> STATES = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA",
            "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    public AddressLines {
        Objects.requireNonNull(postalCode, "O CEP é obrigatório");
        street = required(street, "a rua", STREET_MAX);
        number = required(number, "o número (ou S/N)", NUMBER_MAX);
        complement = optional(complement, "O complemento", COMPLEMENT_MAX);
        neighborhood = required(neighborhood, "o bairro", NEIGHBORHOOD_MAX);
        city = required(city, "a cidade", CITY_MAX);
        state = state == null ? "" : state.strip().toUpperCase();
        if (!STATES.contains(state)) {
            throw new InvalidValueException("Estado inválido: use a sigla, como SP");
        }
        reference = optional(reference, "O ponto de referência", REFERENCE_MAX);
    }

    /** Numa linha, para o painel e para a comanda: "Rua das Flores, 120, apto 3 - Centro, Campinas/SP". */
    public String oneLine() {
        return street + ", " + number + (complement == null ? "" : ", " + complement) + " - " + neighborhood
                + ", " + city + "/" + state;
    }

    /** Para o serviço de geocodificação: sem o complemento, que só confunde ("apto 3"). */
    public String geocodingQuery() {
        return street + ", " + number + ", " + neighborhood + ", " + city + " - " + state + ", "
                + postalCode.formatted() + ", Brasil";
    }

    private static String required(String value, String what, int max) {
        String clean = clean(value);
        if (clean == null) {
            throw new InvalidValueException("Informe " + what);
        }
        if (clean.length() > max) {
            throw new InvalidValueException("Texto longo demais em " + what + ": até " + max + " letras");
        }
        return clean;
    }

    private static String optional(String value, String what, int max) {
        String clean = clean(value);
        if (clean != null && clean.length() > max) {
            throw new InvalidValueException(what + " vai até " + max + " letras");
        }
        return clean;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip().replaceAll("\\s+", " ");
    }
}
