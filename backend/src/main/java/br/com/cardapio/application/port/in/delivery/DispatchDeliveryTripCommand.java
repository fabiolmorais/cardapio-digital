package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;

import java.util.List;
import java.util.Objects;

/**
 * "Sair para entrega" com a viagem montada no painel.
 *
 * @param courierId o vínculo do entregador com o restaurante
 * @param stops     os pedidos prontos, na ordem das paradas
 * @param by        quem montou
 */
public record DispatchDeliveryTripCommand(EstablishmentId establishmentId, MembershipId courierId,
                                          List<DeliveryOrderId> stops, UserId by) {

    public DispatchDeliveryTripCommand {
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(courierId);
        Objects.requireNonNull(by);
        stops = List.copyOf(stops);
    }
}
