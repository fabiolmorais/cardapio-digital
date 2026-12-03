package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.exception.PaymentNotAcceptedException;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.model.Money;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * O pedido de delivery ou de retirada (ADR 0016, seção 2): uma comanda com um pedido, mais o que só o
 * delivery tem. Ele nasce recebido, e só vai para a cozinha quando o restaurante aceita.
 *
 * @param publicToken  o token aleatório da página pública do pedido (/p/{token})
 * @param changeFor    para quanto levar troco, no dinheiro; null sem troco
 * @param total        o total dos itens no envio (a taxa de entrega entra na D2)
 * @param prepMinutes  o tempo de preparo combinado: o padrão do restaurante no envio; o aceite pode mudar
 * @param finishedAt   quando foi entregue ou retirado
 */
public record DeliveryOrder(
        DeliveryOrderId id,
        EstablishmentId establishmentId,
        TabId tabId,
        OrderId orderId,
        CustomerId customerId,
        DeliveryKind kind,
        DeliveryStatus status,
        String publicToken,
        PaymentMethod payment,
        Money changeFor,
        Money total,
        int prepMinutes,
        Instant placedAt,
        Instant acceptedAt,
        Instant readyAt,
        Instant finishedAt,
        Instant refusedAt,
        Instant canceledAt,
        String refusalReason
) {

    public DeliveryOrder {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(tabId);
        Objects.requireNonNull(orderId);
        Objects.requireNonNull(customerId);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(status);
        Objects.requireNonNull(publicToken);
        Objects.requireNonNull(payment);
        Objects.requireNonNull(total);
        Objects.requireNonNull(placedAt);
    }

    /**
     * O pedido para retirar no balcão, pagando lá. A forma de pagamento precisa ser uma das que o
     * restaurante aceita na retirada; o troco só vale no dinheiro, e para um valor acima do total.
     */
    public static DeliveryOrder placePickup(EstablishmentId establishmentId, TabId tabId, OrderId orderId,
                                            CustomerId customerId, String publicToken, PaymentMethod payment,
                                            Money changeFor, Money total, DeliverySettings settings, Instant now) {
        Objects.requireNonNull(payment, "forma de pagamento é obrigatória");
        if (!settings.payOnPickup().contains(payment)) {
            throw new PaymentNotAcceptedException("O restaurante não aceita esta forma de pagamento na retirada");
        }
        if (changeFor != null && payment != PaymentMethod.CASH) {
            throw new PaymentNotAcceptedException("Troco só vale para o pagamento em dinheiro");
        }
        if (changeFor != null && changeFor.cents() <= total.cents()) {
            throw new PaymentNotAcceptedException("O troco precisa ser para um valor acima do total do pedido");
        }
        return new DeliveryOrder(DeliveryOrderId.newId(), establishmentId, tabId, orderId, customerId,
                DeliveryKind.PICKUP, DeliveryStatus.RECEIVED, publicToken, payment, changeFor, total,
                settings.prepMinutes(), now, null, null, null, null, null, null);
    }

    /** A previsão de ficar pronto: depois do aceite, o tempo de preparo combinado; antes, null. */
    public Instant readyBy() {
        return acceptedAt == null ? null : acceptedAt.plus(Duration.ofMinutes(prepMinutes));
    }
}
