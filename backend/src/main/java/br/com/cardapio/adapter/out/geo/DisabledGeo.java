package br.com.cardapio.adapter.out.geo;

import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.application.port.out.geo.PostalCodePort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Sem os serviços de mapa configurados (o padrão; liga com app.geo.provider=live ou fake): o CEP, o
 * endereço e a rota respondem "indisponível". A retirada continua funcionando.
 */
@Component
@ConditionalOnProperty(prefix = "app.geo", name = "provider", havingValue = "none", matchIfMissing = true)
class DisabledGeo implements PostalCodePort, GeocodingPort, RoutingPort {

    @Override
    public Optional<PostalAddress> find(PostalCode postalCode) {
        throw new GeoServiceUnavailableException();
    }

    @Override
    public Optional<GeoPoint> locate(String address) {
        throw new GeoServiceUnavailableException();
    }

    @Override
    public OptionalInt distanceMeters(GeoPoint from, GeoPoint to) {
        throw new GeoServiceUnavailableException();
    }
}
