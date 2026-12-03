package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsCommand;
import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsUseCase;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

public class UpdateDeliverySettingsService implements UpdateDeliverySettingsUseCase {

    private final DeliverySettingsPort settings;
    private final Clock clock;

    public UpdateDeliverySettingsService(DeliverySettingsPort settings, Clock clock) {
        this.settings = settings;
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
        return updated;
    }
}
