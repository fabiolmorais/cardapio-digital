package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.exception.BelowMinimumOrderException;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.delivery.exception.PaymentNotAcceptedException;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.OrderItemStatus;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.model.Money;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * O pedido de delivery ou de retirada (ADR 0016, seção 2): uma comanda com um pedido, mais o que só o
 * delivery tem. Ele nasce recebido, e só vai para a cozinha quando o restaurante aceita.
 *
 * @param publicToken  o token aleatório da página pública do pedido (/p/{token})
 * @param changeFor    para quanto levar troco, no dinheiro; null sem troco
 * @param total        o total dos itens no envio, sem a taxa de entrega
 * @param deliveryFee  a taxa de entrega da faixa, no envio; zero na retirada
 * @param destination  para onde entregar; null na retirada
 * @param prepMinutes  o tempo de preparo combinado: o padrão do restaurante no envio; o aceite pode mudar
 * @param dispatchedAt quando saiu para a entrega; null na retirada e antes de sair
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
        Money deliveryFee,
        DeliveryDestination destination,
        int prepMinutes,
        Instant placedAt,
        Instant acceptedAt,
        Instant readyAt,
        Instant dispatchedAt,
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
        Objects.requireNonNull(deliveryFee);
        Objects.requireNonNull(placedAt);
        if ((kind == DeliveryKind.DELIVERY) != (destination != null)) {
            throw new IllegalArgumentException("Só o pedido de entrega tem o endereço");
        }
        if (kind == DeliveryKind.PICKUP && !deliveryFee.isZero()) {
            throw new IllegalArgumentException("A retirada não tem taxa de entrega");
        }
    }

    /**
     * O pedido para retirar no balcão, pagando lá. A forma de pagamento precisa ser uma das que o
     * restaurante aceita na retirada; o troco só vale no dinheiro, e para um valor acima do total.
     */
    public static DeliveryOrder placePickup(EstablishmentId establishmentId, TabId tabId, OrderId orderId,
                                            CustomerId customerId, String publicToken, PaymentMethod payment,
                                            Money changeFor, Money total, DeliverySettings settings, Instant now) {
        requirePayment(payment, settings.payOnPickup(), "na retirada", changeFor, total);
        return new DeliveryOrder(DeliveryOrderId.newId(), establishmentId, tabId, orderId, customerId,
                DeliveryKind.PICKUP, DeliveryStatus.RECEIVED, publicToken, payment, changeFor, total, Money.ZERO,
                null, settings.prepMinutes(), now, null, null, null, null, null, null, null);
    }

    /**
     * O pedido para entregar no endereço, pagando ao motoboy (ADR 0016, seções 2 e 4). Os itens precisam
     * chegar ao pedido mínimo; a taxa vem da faixa da distância; o troco é sobre os itens mais a taxa.
     */
    public static DeliveryOrder placeDelivery(EstablishmentId establishmentId, TabId tabId, OrderId orderId,
                                              CustomerId customerId, String publicToken, PaymentMethod payment,
                                              Money changeFor, Money total, Money fee, DeliveryDestination destination,
                                              DeliverySettings settings, DeliveryArea area, Instant now) {
        Objects.requireNonNull(destination, "o endereço é obrigatório na entrega");
        Objects.requireNonNull(fee, "a taxa é obrigatória na entrega");
        if (area.belowMinimum(total)) {
            throw new BelowMinimumOrderException(area.minimumOrder());
        }
        requirePayment(payment, area.payOnDelivery(), "na entrega", changeFor, total.plus(fee));
        return new DeliveryOrder(DeliveryOrderId.newId(), establishmentId, tabId, orderId, customerId,
                DeliveryKind.DELIVERY, DeliveryStatus.RECEIVED, publicToken, payment, changeFor, total, fee,
                destination, settings.prepMinutes(), now, null, null, null, null, null, null, null);
    }

    private static void requirePayment(PaymentMethod payment, Set<PaymentMethod> accepted, String where,
                                       Money changeFor, Money amount) {
        Objects.requireNonNull(payment, "forma de pagamento é obrigatória");
        if (!accepted.contains(payment)) {
            throw new PaymentNotAcceptedException("O restaurante não aceita esta forma de pagamento " + where);
        }
        if (changeFor != null && payment != PaymentMethod.CASH) {
            throw new PaymentNotAcceptedException("Troco só vale para o pagamento em dinheiro");
        }
        if (changeFor != null && changeFor.cents() <= amount.cents()) {
            throw new PaymentNotAcceptedException("O troco precisa ser para um valor acima do total do pedido");
        }
    }

    /** O tamanho do motivo da recusa, que o cliente lê. */
    public static final int MAX_REASON = 200;

    /**
     * O restaurante aceita, com o tempo de preparo combinado agora (o padrão, ou outro escolhido no
     * painel): o pedido vai para a cozinha. Só o pedido recebido, ainda sem resposta.
     */
    public DeliveryOrder accept(int minutes, Instant now) {
        if (minutes < DeliverySettings.MIN_PREP_MINUTES || minutes > DeliverySettings.MAX_PREP_MINUTES) {
            throw new InvalidValueException("O tempo de preparo vai de " + DeliverySettings.MIN_PREP_MINUTES
                    + " a " + DeliverySettings.MAX_PREP_MINUTES + " minutos");
        }
        require(DeliveryStatus.RECEIVED, "Este pedido já foi respondido");
        return with(DeliveryStatus.ACCEPTED, minutes, now, readyAt, finishedAt, refusedAt, refusalReason);
    }

    /** O restaurante recusa, com o motivo que o cliente vai ler. Só o pedido ainda sem resposta. */
    public DeliveryOrder refuse(String reason, Instant now) {
        String text = reason == null ? "" : reason.strip();
        if (text.isEmpty()) {
            throw new InvalidValueException("Diga ao cliente o motivo da recusa");
        }
        if (text.length() > MAX_REASON) {
            throw new InvalidValueException("O motivo pode ter até " + MAX_REASON + " letras");
        }
        require(DeliveryStatus.RECEIVED, "Este pedido já foi respondido");
        return with(DeliveryStatus.REFUSED, prepMinutes, acceptedAt, readyAt, finishedAt, now, text);
    }

    /** A cozinha terminou todos os itens: o pedido espera o cliente (ou o motoboy, na entrega). */
    public DeliveryOrder markReady(Instant now) {
        require(DeliveryStatus.ACCEPTED, "Este pedido não está em preparo");
        return with(DeliveryStatus.READY, prepMinutes, acceptedAt, now, finishedAt, refusedAt, refusalReason);
    }

    /** O cliente buscou e pagou: o pedido de retirada termina. Só o que está pronto. */
    public DeliveryOrder pickUp(Instant now) {
        if (kind != DeliveryKind.PICKUP) {
            throw new DeliveryOrderStateException("Este pedido é de entrega, não de retirada");
        }
        require(DeliveryStatus.READY, "Este pedido ainda não está pronto");
        return with(DeliveryStatus.PICKED_UP, prepMinutes, acceptedAt, readyAt, now, refusedAt, refusalReason);
    }

    /** O pedido de entrega saiu com o motoboy. Só o que está pronto. */
    public DeliveryOrder dispatch(Instant now) {
        if (kind != DeliveryKind.DELIVERY) {
            throw new DeliveryOrderStateException("Este pedido é de retirada, não de entrega");
        }
        require(DeliveryStatus.READY, "Este pedido ainda não está pronto");
        return with(DeliveryStatus.OUT_FOR_DELIVERY, prepMinutes, acceptedAt, readyAt, now, finishedAt, refusedAt,
                refusalReason);
    }

    /** O motoboy entregou e recebeu: o pedido de entrega termina. Só o que saiu para a entrega. */
    public DeliveryOrder deliver(Instant now) {
        require(DeliveryStatus.OUT_FOR_DELIVERY, "Este pedido ainda não saiu para a entrega");
        return with(DeliveryStatus.DELIVERED, prepMinutes, acceptedAt, readyAt, dispatchedAt, now, refusedAt,
                refusalReason);
    }

    /** O que o cliente paga, com os itens de agora: os itens mais a taxa de entrega. */
    public Money amountDue(Money itemsNow) {
        return itemsNow.plus(deliveryFee);
    }

    /**
     * A cozinha terminou o pedido: todo item que não foi cancelado está pronto (ou já foi entregue ao
     * cliente). Sem nenhum item de pé, não: o pedido inteiro cancelado não fica "pronto".
     */
    public static boolean kitchenDone(List<OrderItem> items) {
        List<OrderItem> standing = items.stream().filter(i -> i.status() != OrderItemStatus.CANCELED).toList();
        return !standing.isEmpty() && standing.stream()
                .allMatch(i -> i.status() == OrderItemStatus.READY || i.status() == OrderItemStatus.DELIVERED);
    }

    private void require(DeliveryStatus expected, String message) {
        if (status != expected) {
            throw new DeliveryOrderStateException(message);
        }
    }

    private DeliveryOrder with(DeliveryStatus newStatus, int minutes, Instant accepted, Instant ready,
                               Instant finished, Instant refused, String reason) {
        return with(newStatus, minutes, accepted, ready, dispatchedAt, finished, refused, reason);
    }

    private DeliveryOrder with(DeliveryStatus newStatus, int minutes, Instant accepted, Instant ready,
                               Instant dispatched, Instant finished, Instant refused, String reason) {
        return new DeliveryOrder(id, establishmentId, tabId, orderId, customerId, kind, newStatus, publicToken,
                payment, changeFor, total, deliveryFee, destination, minutes, placedAt, accepted, ready, dispatched,
                finished, refused, canceledAt, reason);
    }

    /** A previsão de ficar pronto: depois do aceite, o tempo de preparo combinado; antes, null. */
    public Instant readyBy() {
        return acceptedAt == null ? null : acceptedAt.plus(Duration.ofMinutes(prepMinutes));
    }
}
