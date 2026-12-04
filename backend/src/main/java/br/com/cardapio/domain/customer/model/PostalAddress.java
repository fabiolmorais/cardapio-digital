package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.shared.model.PostalCode;

import java.util.Objects;

/**
 * O que o serviço de CEP devolve: a rua, o bairro, a cidade e o estado. Em CEP de cidade pequena
 * (um CEP para a cidade toda), a rua e o bairro vêm vazios e o cliente preenche.
 */
public record PostalAddress(PostalCode postalCode, String street, String neighborhood, String city, String state) {

    public PostalAddress {
        Objects.requireNonNull(postalCode);
        street = street == null ? "" : street.strip();
        neighborhood = neighborhood == null ? "" : neighborhood.strip();
        city = city == null ? "" : city.strip();
        state = state == null ? "" : state.strip();
    }
}
