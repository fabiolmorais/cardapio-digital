package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;

import java.util.Optional;

public interface DeliverySettingsPort {

    /** Vazio se o restaurante nunca mexeu: valem os padrões (DeliverySettings.defaults). */
    Optional<DeliverySettings> find(EstablishmentId establishmentId);

    void save(DeliverySettings settings);
}
