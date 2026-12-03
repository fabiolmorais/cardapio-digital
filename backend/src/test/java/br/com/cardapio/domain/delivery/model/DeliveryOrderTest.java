package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.exception.PaymentNotAcceptedException;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.TabId;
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
}
