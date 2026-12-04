package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTrip;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Uma viagem na rua, com o que vem de outras tabelas: o nome do entregador e, de cada parada, o número
 * do pedido, o cliente e o passo.
 *
 * @param stops as paradas, na ordem da viagem
 */
public record DeliveryTripView(DeliveryTrip trip, String courierName, List<Stop> stops) {

    public DeliveryTripView {
        Objects.requireNonNull(trip);
        Objects.requireNonNull(courierName);
        stops = List.copyOf(stops);
    }

    /** @param finishedAt quando foi entregue; null enquanto não */
    public record Stop(DeliveryOrderId id, int number, String customerName, DeliveryStatus status,
                       Instant finishedAt) {
    }
}
