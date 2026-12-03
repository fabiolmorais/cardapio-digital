package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.GetDeliverySettingsUseCase;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

public class GetDeliverySettingsService implements GetDeliverySettingsUseCase {

    private final DeliverySettingsPort settings;
    private final Clock clock;

    public GetDeliverySettingsService(DeliverySettingsPort settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DeliverySettings get(EstablishmentId establishmentId) {
        return settings.find(establishmentId)
                .orElseGet(() -> DeliverySettings.defaults(establishmentId, clock.instant()));
    }
}
