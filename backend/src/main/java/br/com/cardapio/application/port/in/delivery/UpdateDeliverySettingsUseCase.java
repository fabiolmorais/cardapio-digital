package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.delivery.model.DeliverySettings;

public interface UpdateDeliverySettingsUseCase {

    DeliverySettings update(UpdateDeliverySettingsCommand command);
}
