package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryHours;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public record UpdateDeliverySettingsCommand(EstablishmentId establishmentId, boolean enabled, String pickupAddress,
                                            int prepMinutes, Set<PaymentMethod> payOnPickup, boolean autoAccept,
                                            boolean payOnPickupKnownOnly, List<DeliveryHours> hours) {

    public UpdateDeliverySettingsCommand {
        Objects.requireNonNull(establishmentId);
    }
}
