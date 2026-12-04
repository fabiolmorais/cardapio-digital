package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Membership;
import br.com.cardapio.domain.account.model.PasswordHash;
import br.com.cardapio.domain.account.model.Role;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryTripTest {

    private static final Instant NOW = Instant.parse("2026-12-04T22:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(900);
    private final EstablishmentId sakura = EstablishmentId.newId();
    private final UserId marina = UserId.newId();
    private final DeliverySettings settings = new DeliverySettings(DeliverySettingsId.newId(), sakura, true, false,
            "Rua das Flores, 120", 25, Set.of(PaymentMethod.PIX, PaymentMethod.CASH), false, false, false, List.of(), NOW);
    private final DeliveryArea area = DeliveryArea.defaults(sakura, NOW).update(true,
            new GeoPoint(-23.5505, -46.6333), List.of(new DeliveryFeeBand(5000, Money.ofCents(900))),
            Money.ofCents(3000), Set.of(PaymentMethod.PIX, PaymentMethod.CASH), NOW);
    private final Membership diego = Membership.teamMember(UserId.newId(), sakura, Role.COURIER,
            new PasswordHash("hash"));

    private DeliveryOrder placed() {
        return DeliveryOrder.placeDelivery(sakura, TabId.newId(), OrderId.newId(), CustomerId.newId(), "token",
                PaymentMethod.PIX, null, Money.ofCents(5980), Money.ofCents(900),
                new DeliveryDestination(CustomerAddressId.newId(), "Avenida Paulista, 1000", null,
                        new GeoPoint(-23.53, -46.63), 2891), settings, area, NOW);
    }

    private DeliveryOrder ready() {
        return placed().accept(20, NOW).markReady(NOW);
    }

    @Test
    void theTripLeavesWithTheReadyOrdersInTheOrderOfTheStops() {
        DeliveryOrder first = ready();
        DeliveryOrder second = ready();
        DeliveryTrip trip = DeliveryTrip.dispatch(sakura, diego, List.of(second, first), marina, NOW);
        assertThat(trip.stops()).containsExactly(second.id(), first.id());
        assertThat(trip.courierId()).isEqualTo(diego.id());
        assertThat(trip.assembledBy()).isEqualTo(marina);
        assertThat(trip.status()).isEqualTo(DeliveryTripStatus.OUT);
        assertThat(trip.dispatchedAt()).isEqualTo(NOW);
        assertThat(trip.finishedAt()).isNull();
    }

    @Test
    void onlyAnActiveCourierOfThisRestaurantTakesTheTrip() {
        List<DeliveryOrder> stops = List.of(ready());
        Membership waiter = Membership.teamMember(UserId.newId(), sakura, Role.STAFF, new PasswordHash("hash"));
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, waiter, stops, marina, NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego.deactivate(), stops, marina, NOW))
                .isInstanceOf(InvalidValueException.class);
        Membership elsewhere = Membership.teamMember(UserId.newId(), EstablishmentId.newId(), Role.COURIER,
                new PasswordHash("hash"));
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, elsewhere, stops, marina, NOW))
                .isInstanceOf(InvalidValueException.class);
    }

    @Test
    void theTripNeedsOneToTenDifferentOrders() {
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, List.of(), marina, NOW))
                .isInstanceOf(InvalidValueException.class);
        DeliveryOrder order = ready();
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, List.of(order, order), marina, NOW))
                .isInstanceOf(InvalidValueException.class);
        List<DeliveryOrder> eleven = new ArrayList<>();
        for (int i = 0; i <= DeliveryTrip.MAX_STOPS; i++) {
            eleven.add(ready());
        }
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, eleven, marina, NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThat(DeliveryTrip.dispatch(sakura, diego, eleven.subList(0, DeliveryTrip.MAX_STOPS), marina, NOW)
                .stops()).hasSize(DeliveryTrip.MAX_STOPS);
    }

    @Test
    void onlyReadyDeliveryOrdersLeave() {
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, List.of(ready(), placed()), marina, NOW))
                .isInstanceOf(DeliveryOrderStateException.class);
        DeliveryOrder out = ready().dispatch(NOW);
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, List.of(out), marina, NOW))
                .isInstanceOf(DeliveryOrderStateException.class);
        DeliveryOrder pickup = DeliveryOrder.placePickup(sakura, TabId.newId(), OrderId.newId(), CustomerId.newId(),
                "token", PaymentMethod.PIX, null, Money.ofCents(5980), settings, NOW).accept(20, NOW).markReady(NOW);
        assertThatThrownBy(() -> DeliveryTrip.dispatch(sakura, diego, List.of(pickup), marina, NOW))
                .isInstanceOf(DeliveryOrderStateException.class);
    }

    @Test
    void theTripFinishesWhenTheLastStopIsDelivered() {
        DeliveryOrder first = ready().dispatch(NOW);
        DeliveryOrder second = ready().dispatch(NOW);
        DeliveryTrip trip = DeliveryTrip.dispatch(sakura, diego, List.of(ready(), ready()), marina, NOW);
        trip = new DeliveryTrip(trip.id(), sakura, diego.id(), marina, List.of(first.id(), second.id()),
                DeliveryTripStatus.OUT, NOW, null);

        // A primeira entregue: a viagem continua na rua.
        DeliveryTrip still = trip.finishIfDone(List.of(first.deliver(LATER), second), LATER);
        assertThat(still).isSameAs(trip);
        // A última entregue: termina agora.
        DeliveryTrip finished = trip.finishIfDone(List.of(first.deliver(LATER), second.deliver(LATER)), LATER);
        assertThat(finished.status()).isEqualTo(DeliveryTripStatus.FINISHED);
        assertThat(finished.finishedAt()).isEqualTo(LATER);
        // Terminada, fica como está.
        assertThat(finished.finishIfDone(List.of(), LATER.plusSeconds(60))).isSameAs(finished);
        // Sem saber de uma parada, não termina.
        assertThat(trip.finishIfDone(List.of(first.deliver(LATER)), LATER)).isSameAs(trip);
    }
}
