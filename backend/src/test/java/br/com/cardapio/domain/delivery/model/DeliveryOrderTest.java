package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.delivery.exception.PaymentNotAcceptedException;
import br.com.cardapio.domain.menu.model.MenuCategoryId;
import br.com.cardapio.domain.menu.model.Product;
import br.com.cardapio.domain.menu.model.ProductDetails;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.OrderLine;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryOrderTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");
    private final EstablishmentId sakura = EstablishmentId.newId();
    private final DeliverySettings settings = new DeliverySettings(DeliverySettingsId.newId(), sakura, true, false,
            "Rua das Flores, 120", 25, Set.of(PaymentMethod.PIX, PaymentMethod.CASH), false, false, List.of(), NOW);

    private DeliveryOrder pickup(PaymentMethod payment, Money changeFor) {
        return DeliveryOrder.placePickup(sakura, TabId.newId(), OrderId.newId(), CustomerId.newId(), "token",
                payment, changeFor, Money.ofCents(6680), settings, NOW);
    }

    @Test
    void theOrderIsBornReceivedWithTheDefaultPrepTime() {
        DeliveryOrder order = pickup(PaymentMethod.PIX, null);
        assertThat(order.status()).isEqualTo(DeliveryStatus.RECEIVED);
        assertThat(order.kind()).isEqualTo(DeliveryKind.PICKUP);
        assertThat(order.prepMinutes()).isEqualTo(25);
        // Sem o aceite, ainda não há previsão.
        assertThat(order.readyBy()).isNull();
    }

    @Test
    void onlyThePaymentsTheRestaurantAcceptsAtPickup() {
        assertThatThrownBy(() -> pickup(PaymentMethod.CARD, null)).isInstanceOf(PaymentNotAcceptedException.class);
    }

    @Test
    void changeOnlyWithCashAndAboveTheTotal() {
        assertThat(pickup(PaymentMethod.CASH, Money.ofCents(10000)).changeFor()).isEqualTo(Money.ofCents(10000));
        assertThatThrownBy(() -> pickup(PaymentMethod.PIX, Money.ofCents(10000)))
                .isInstanceOf(PaymentNotAcceptedException.class);
        assertThatThrownBy(() -> pickup(PaymentMethod.CASH, Money.ofCents(6680)))
                .isInstanceOf(PaymentNotAcceptedException.class);
    }

    @Test
    void finishedStatuses() {
        assertThat(DeliveryStatus.PICKED_UP.isFinished()).isTrue();
        assertThat(DeliveryStatus.REFUSED.isFinished()).isTrue();
        assertThat(DeliveryStatus.RECEIVED.isFinished()).isFalse();
        assertThat(DeliveryStatus.READY.isFinished()).isFalse();
    }

    private static final Instant LATER = NOW.plusSeconds(60);

    @Test
    void theAcceptSetsThePrepTimeAndTheForecast() {
        DeliveryOrder accepted = pickup(PaymentMethod.PIX, null).accept(40, LATER);
        assertThat(accepted.status()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(accepted.prepMinutes()).isEqualTo(40);
        assertThat(accepted.acceptedAt()).isEqualTo(LATER);
        assertThat(accepted.readyBy()).isEqualTo(LATER.plusSeconds(40 * 60));
        // Responder de novo não vale: outra pessoa já respondeu.
        assertThatThrownBy(() -> accepted.accept(20, LATER)).isInstanceOf(DeliveryOrderStateException.class);
        assertThatThrownBy(() -> accepted.refuse("Cozinha cheia", LATER))
                .isInstanceOf(DeliveryOrderStateException.class);
    }

    @Test
    void thePrepTimeStaysBetweenFiveMinutesAndThreeHours() {
        DeliveryOrder order = pickup(PaymentMethod.PIX, null);
        assertThatThrownBy(() -> order.accept(4, LATER)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> order.accept(181, LATER)).isInstanceOf(InvalidValueException.class);
        assertThat(order.accept(5, LATER).prepMinutes()).isEqualTo(5);
    }

    @Test
    void theRefusalNeedsTheReasonTheCustomerReads() {
        DeliveryOrder order = pickup(PaymentMethod.PIX, null);
        assertThatThrownBy(() -> order.refuse("  ", LATER)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> order.refuse("x".repeat(201), LATER)).isInstanceOf(InvalidValueException.class);
        DeliveryOrder refused = order.refuse("  Acabou o salmão por hoje. ", LATER);
        assertThat(refused.status()).isEqualTo(DeliveryStatus.REFUSED);
        assertThat(refused.refusalReason()).isEqualTo("Acabou o salmão por hoje.");
        assertThat(refused.refusedAt()).isEqualTo(LATER);
    }

    @Test
    void readyOnlyAfterTheAcceptAndPickedUpOnlyWhenReady() {
        DeliveryOrder order = pickup(PaymentMethod.CASH, Money.ofCents(10000));
        assertThatThrownBy(() -> order.markReady(LATER)).isInstanceOf(DeliveryOrderStateException.class);
        DeliveryOrder accepted = order.accept(25, LATER);
        assertThatThrownBy(() -> accepted.pickUp(LATER)).isInstanceOf(DeliveryOrderStateException.class);
        DeliveryOrder ready = accepted.markReady(LATER);
        assertThat(ready.status()).isEqualTo(DeliveryStatus.READY);
        assertThat(ready.readyAt()).isEqualTo(LATER);
        DeliveryOrder pickedUp = ready.pickUp(LATER.plusSeconds(300));
        assertThat(pickedUp.status()).isEqualTo(DeliveryStatus.PICKED_UP);
        assertThat(pickedUp.finishedAt()).isEqualTo(LATER.plusSeconds(300));
        assertThat(pickedUp.status().isFinished()).isTrue();
    }

    @Test
    void theKitchenIsDoneWhenEveryItemStillStandingIsReady() {
        Product guioza = Product.create(sakura, MenuCategoryId.newId(),
                new ProductDetails("Guioza", "", Money.ofCents(2990), null, false), true, 0);
        OrderId orderId = OrderId.newId();
        OrderItem first = OrderItem.from(orderId, guioza, new OrderLine(guioza.id(), 1, null), NOW);
        OrderItem second = OrderItem.from(orderId, guioza, new OrderLine(guioza.id(), 2, null), NOW);
        UserId kenji = UserId.newId();

        assertThat(DeliveryOrder.kitchenDone(List.of(first.markReady(LATER), second))).isFalse();
        assertThat(DeliveryOrder.kitchenDone(List.of(first.markReady(LATER), second.markReady(LATER)))).isTrue();
        // O cancelado não segura o pedido; já entregue conta como pronto.
        assertThat(DeliveryOrder.kitchenDone(List.of(first.deliver(kenji, LATER),
                second.cancelByStaff(kenji, "Acabou", 2, LATER).canceled()))).isTrue();
        // Tudo cancelado não é "pronto".
        assertThat(DeliveryOrder.kitchenDone(List.of(first.cancelByStaff(kenji, "Acabou", 1, LATER).canceled())))
                .isFalse();
    }
}
