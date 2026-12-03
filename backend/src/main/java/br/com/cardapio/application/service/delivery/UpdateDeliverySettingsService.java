package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsCommand;
import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsUseCase;
import br.com.cardapio.application.port.out.delivery.DeliveryPlacesPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.floor.model.DiningTable;
import br.com.cardapio.domain.floor.model.SectorId;
import br.com.cardapio.domain.floor.model.TableKind;
import br.com.cardapio.domain.floor.model.TableToken;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

public class UpdateDeliverySettingsService implements UpdateDeliverySettingsUseCase {

    /** Os nomes que aparecem nos relatórios, na cozinha e na comanda impressa. */
    static final String SECTOR_NAME = "Delivery";
    static final String DELIVERY_PLACE = "Delivery";
    static final String PICKUP_PLACE = "Retirada";

    private final DeliverySettingsPort settings;
    private final DeliveryPlacesPort places;
    private final RandomTokenGenerator tokens;
    private final Clock clock;

    public UpdateDeliverySettingsService(DeliverySettingsPort settings, DeliveryPlacesPort places,
                                         RandomTokenGenerator tokens, Clock clock) {
        this.settings = settings;
        this.places = places;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    @Transactional
    public DeliverySettings update(UpdateDeliverySettingsCommand command) {
        Instant now = clock.instant();
        DeliverySettings current = settings.find(command.establishmentId())
                .orElseGet(() -> DeliverySettings.defaults(command.establishmentId(), now));
        DeliverySettings updated = current.update(command.enabled(), command.pickupAddress(), command.prepMinutes(),
                command.payOnPickup(), command.autoAccept(), command.payOnPickupKnownOnly(), command.hours(), now);
        settings.save(updated);
        if (updated.enabled()) {
            ensurePlaces(command.establishmentId(), now);
        }
        return updated;
    }

    /**
     * Ligar o delivery cria o setor Delivery e os lugares Delivery e Retirada (ADR 0016), uma vez
     * só: desligar não apaga nada (os pedidos antigos apontam para eles), e ligar de novo reaproveita.
     */
    private void ensurePlaces(EstablishmentId establishmentId, Instant now) {
        SectorId sector = places.ensureSector(establishmentId, SectorId.newId(), SECTOR_NAME);
        for (TableKind kind : new TableKind[] {TableKind.DELIVERY, TableKind.PICKUP}) {
            if (places.find(establishmentId, kind).isEmpty()) {
                places.ensurePlace(DiningTable.createOffPremises(establishmentId, sector,
                        kind == TableKind.DELIVERY ? DELIVERY_PLACE : PICKUP_PLACE, kind,
                        new TableToken(tokens.generate()), now));
            }
        }
    }
}
