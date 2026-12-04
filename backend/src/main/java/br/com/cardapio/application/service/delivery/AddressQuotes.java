package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.AddressQuote;
import br.com.cardapio.application.port.in.delivery.AddressQuote.Status;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.delivery.model.DeliveryArea;

import java.time.Instant;
import java.util.OptionalInt;

/**
 * Se o restaurante entrega no endereço, e por quanto (ADR 0016, seção 4). A distância pela rota é
 * calculada só quando falta (pino novo, ou o restaurante mudou o ponto de saída) e fica guardada no
 * endereço: os pedidos seguintes não consultam o serviço de rotas.
 */
final class AddressQuotes {

    private AddressQuotes() {
    }

    static AddressQuote quote(CustomerAddress address, DeliveryArea area, RoutingPort routing,
                              CustomerAddressPort addresses, Instant now) {
        boolean pinValid = address.pinValidAt(now);
        var pin = pinValid ? address.pin() : null;
        if (!area.delivers()) {
            return new AddressQuote(address.id(), address.lines(), pin, Status.NOT_DELIVERING, null, null);
        }
        if (!pinValid) {
            return new AddressQuote(address.id(), address.lines(), null, Status.NEEDS_PIN, null, null);
        }
        CustomerAddress measured = address;
        if (address.routeDistanceMeters() == null) {
            OptionalInt meters;
            try {
                meters = routing.distanceMeters(area.origin(), address.pin());
            } catch (GeoServiceUnavailableException e) {
                return new AddressQuote(address.id(), address.lines(), pin, Status.UNAVAILABLE, null, null);
            }
            if (meters.isEmpty()) {
                return new AddressQuote(address.id(), address.lines(), pin, Status.NO_ROUTE, null, null);
            }
            measured = address.withRouteDistance(meters.getAsInt());
            addresses.save(measured);
        }
        int distance = measured.routeDistanceMeters();
        return area.feeFor(distance)
                .map(fee -> new AddressQuote(address.id(), address.lines(), pin, Status.DELIVERS, distance, fee))
                .orElseGet(() -> new AddressQuote(address.id(), address.lines(), pin, Status.OUT_OF_AREA, distance,
                        null));
    }
}
