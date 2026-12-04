package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.customer.model.AddressLines;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.shared.model.GeoPoint;

import java.util.List;

/**
 * O endereço de entrega no link do delivery (ADR 0016, seção 5): o CEP traz a rua, a geocodificação
 * põe o pino perto, o cliente confirma o pino no mapa e o endereço fica salvo, com a distância pela
 * rota e a taxa. Tudo, menos o CEP, pede o celular identificado (o cookie).
 */
public interface CustomerAddressesUseCase {

    PostalAddress lookUpPostalCode(String slug, String postalCode);

    List<AddressQuote> list(String slug, String sessionToken);

    /** O ponto aproximado do endereço, para o pino começar perto (não guarda nada). */
    GeoPoint locate(String slug, String sessionToken, AddressLines lines);

    /** Salva o endereço com o pino confirmado; a resposta diz se entrega e por quanto. */
    AddressQuote add(String slug, String sessionToken, AddressLines lines, GeoPoint pin);

    /** Confirma o pino de novo (venceu, ou o cliente arrastou). */
    AddressQuote repin(String slug, String sessionToken, CustomerAddressId id, GeoPoint pin);

    void remove(String slug, String sessionToken, CustomerAddressId id);
}
