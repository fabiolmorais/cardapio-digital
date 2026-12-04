package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryHours;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * @param courierAssembles o entregador monta a própria viagem; null mantém como está (quem não manda a opção
 *                         não a desliga sem querer)
 */
public record UpdateDeliverySettingsCommand(EstablishmentId establishmentId, boolean enabled, String pickupAddress,
                                            int prepMinutes, Set<PaymentMethod> payOnPickup, boolean autoAccept,
                                            boolean payOnPickupKnownOnly, Boolean courierAssembles,
                                            List<DeliveryHours> hours) {

    public UpdateDeliverySettingsCommand {
        Objects.requireNonNull(establishmentId);
    }
}
