package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.ManageDeliveryAreaUseCase;
import br.com.cardapio.application.port.in.delivery.UpdateDeliveryAreaCommand;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.application.port.out.geo.GeocodingPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.AddressNotLocatedException;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

public class ManageDeliveryAreaService implements ManageDeliveryAreaUseCase {

    static final int ADDRESS_MAX = 200;

    private final DeliveryAreaPort areas;
    private final CustomerAddressPort addresses;
    private final GeocodingPort geocoding;
    private final Clock clock;

    public ManageDeliveryAreaService(DeliveryAreaPort areas, CustomerAddressPort addresses, GeocodingPort geocoding,
                                     Clock clock) {
        this.areas = areas;
        this.addresses = addresses;
        this.geocoding = geocoding;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryArea get(EstablishmentId establishmentId) {
        return areas.find(establishmentId).orElseGet(() -> DeliveryArea.defaults(establishmentId, clock.instant()));
    }

    @Override
    @Transactional
    public DeliveryArea update(UpdateDeliveryAreaCommand command) {
        Instant now = clock.instant();
        DeliveryArea current = areas.find(command.establishmentId())
                .orElseGet(() -> DeliveryArea.defaults(command.establishmentId(), now));
        DeliveryArea updated = current.update(command.delivers(), command.origin(), command.bands(),
                command.minimumOrder(), command.payOnDelivery(), now);
        areas.save(updated);
        if (updated.originChangedFrom(current)) {
            addresses.clearRouteDistances(command.establishmentId());
        }
        return updated;
    }

    /** Uma consulta paga ao Google: só o dono e o gerente chegam aqui, e o resultado não é guardado. */
    @Override
    public GeoPoint locate(EstablishmentId establishmentId, String address) {
        String clean = address == null ? "" : address.strip();
        if (clean.isEmpty() || clean.length() > ADDRESS_MAX) {
            throw new InvalidValueException("Escreva o endereço do restaurante, com a cidade");
        }
        return geocoding.locate(clean + ", Brasil").orElseThrow(AddressNotLocatedException::new);
    }
}
