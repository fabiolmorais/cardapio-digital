package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;

public interface GetDeliverySettingsUseCase {

    /** As configurações do delivery do restaurante (os padrões, se nunca mudadas). */
    DeliverySettings get(EstablishmentId establishmentId);
}
