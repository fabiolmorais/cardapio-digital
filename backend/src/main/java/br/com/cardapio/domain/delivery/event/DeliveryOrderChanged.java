package br.com.cardapio.domain.delivery.event;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.shared.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;

/**
 * Um pedido de delivery ou de retirada chegou ou mudou de passo: o painel Delivery busca de novo. Só os
 * ids e o status, como os outros eventos: nem o nome nem o telefone do cliente.
 */
public record DeliveryOrderChanged(
        EstablishmentId establishmentId,
        DeliveryOrderId deliveryOrderId,
        DeliveryStatus status,
        Instant occurredAt
) implements DomainEvent {

    public DeliveryOrderChanged {
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(deliveryOrderId);
        Objects.requireNonNull(status);
        Objects.requireNonNull(occurredAt);
    }

    public static DeliveryOrderChanged of(DeliveryOrder order, Instant now) {
        return new DeliveryOrderChanged(order.establishmentId(), order.id(), order.status(), now);
    }
}
