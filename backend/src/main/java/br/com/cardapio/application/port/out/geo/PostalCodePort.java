package br.com.cardapio.application.port.out.geo;

import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.shared.model.PostalCode;

import java.util.Optional;

/**
 * O serviço de CEP (ADR 0016, seção 5): a rua, o bairro e a cidade de um CEP. Vazio quando o CEP não
 * existe; {@code GeoServiceUnavailableException} quando o serviço não responde.
 */
public interface PostalCodePort {

    Optional<PostalAddress> find(PostalCode postalCode);
}
