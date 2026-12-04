package br.com.cardapio.support;

import br.com.cardapio.application.port.out.delivery.DeliveryBoardEntry;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.OrderId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Nenhum pedido de delivery: para os testes da cozinha com pedidos da mesa. */
public final class NoDeliveryOrders implements DeliveryOrderPort {

    @Override
    public void insert(DeliveryOrder order) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Optional<DeliveryOrder> findByToken(String publicToken) {
        return Optional.empty();
    }

    @Override
    public boolean hasFinishedOrder(EstablishmentId establishmentId, CustomerId customerId) {
        return false;
    }

    @Override
    public long countPlacedSince(EstablishmentId establishmentId, CustomerId customerId, Instant since) {
        return 0;
    }

    @Override
    public Optional<DeliveryOrder> findById(EstablishmentId establishmentId, DeliveryOrderId id) {
        return Optional.empty();
    }

    @Override
    public Optional<DeliveryOrder> findByOrder(EstablishmentId establishmentId, OrderId orderId) {
        return Optional.empty();
    }

    @Override
    public boolean update(DeliveryOrder changed, DeliveryStatus expectedStatus) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<DeliveryBoardEntry> findActive(EstablishmentId establishmentId) {
        return List.of();
    }

    @Override
    public long countPlacedSince(EstablishmentId establishmentId, Instant since) {
        return 0;
    }

    @Override
    public int forgetPointsPlacedBefore(Instant cutoff) {
        return 0;
    }
}
