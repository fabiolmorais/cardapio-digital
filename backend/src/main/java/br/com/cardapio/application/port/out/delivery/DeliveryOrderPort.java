package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;

import java.time.Instant;
import java.util.Optional;

/** Os pedidos de delivery e de retirada. */
public interface DeliveryOrderPort {

    void insert(DeliveryOrder order);

    /**
     * O pedido da página pública. O token é aleatório e único no sistema: ele sozinho diz o
     * restaurante, como o token da mesa.
     */
    Optional<DeliveryOrder> findByToken(String publicToken);

    /** O cliente já recebeu (ou retirou) um pedido neste restaurante: a trava contra trote. */
    boolean hasFinishedOrder(EstablishmentId establishmentId, CustomerId customerId);

    /** Quantos pedidos o cliente enviou depois do instante (o limite contra trote). */
    long countPlacedSince(EstablishmentId establishmentId, CustomerId customerId, Instant since);
}
