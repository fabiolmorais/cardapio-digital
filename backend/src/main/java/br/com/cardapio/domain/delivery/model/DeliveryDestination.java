package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;

import java.util.Objects;

/**
 * Para onde vai o pedido de entrega: a cópia do endereço salvo naquela hora (ADR 0016, seção 5). O
 * cliente pode mudar ou apagar o endereço depois, e o pedido continua dizendo para onde foi.
 *
 * @param addressId      o endereço salvo de onde veio a cópia; null depois da anonimização (LGPD)
 * @param address        "Rua, nº, complemento - Bairro, Cidade/UF"
 * @param reference      o ponto de referência; null sem referência
 * @param point          o pino confirmado; null depois de 30 dias (termos do Google)
 * @param distanceMeters a distância pela rota, que deu a taxa
 */
public record DeliveryDestination(CustomerAddressId addressId, String address, String reference, GeoPoint point,
                                  int distanceMeters) {

    public static final int ADDRESS_MAX = 300;

    public DeliveryDestination {
        Objects.requireNonNull(address);
        if (address.isBlank() || address.length() > ADDRESS_MAX) {
            throw new InvalidValueException("O endereço da entrega vai até " + ADDRESS_MAX + " letras");
        }
        if (distanceMeters < 0) {
            throw new InvalidValueException("A distância não pode ser negativa");
        }
        reference = reference == null || reference.isBlank() ? null : reference;
    }
}
