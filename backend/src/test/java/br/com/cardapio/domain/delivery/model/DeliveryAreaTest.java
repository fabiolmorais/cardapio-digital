package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryAreaTest {

    private static final EstablishmentId SAKURA = new EstablishmentId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");
    private static final GeoPoint ORIGIN = new GeoPoint(-23.5505, -46.6333);

    private static DeliveryFeeBand band(int meters, long cents) {
        return new DeliveryFeeBand(meters, Money.ofCents(cents));
    }

    private static DeliveryArea area(boolean delivers, GeoPoint origin, List<DeliveryFeeBand> bands) {
        return DeliveryArea.defaults(SAKURA, NOW).update(delivers, origin, bands, Money.ZERO,
                Set.of(PaymentMethod.PIX), NOW);
    }

    @Test
    void aNewRestaurantOnlyHasPickup() {
        DeliveryArea area = DeliveryArea.defaults(SAKURA, NOW);
        assertThat(area.delivers()).isFalse();
        assertThat(area.bands()).isEmpty();
        assertThat(area.feeFor(100)).isEmpty();
    }

    /** Bug: o Set.copyOf não tem ordem fixa, e a API devolvia as formas em ordem diferente a cada JVM. */
    @Test
    void thePaymentsOnDeliveryKeepTheOrderOfTheEnum() {
        DeliveryArea area = DeliveryArea.defaults(SAKURA, NOW).update(true, ORIGIN, List.of(band(2000, 500)),
                Money.ZERO, new java.util.LinkedHashSet<>(List.of(PaymentMethod.CASH, PaymentMethod.PIX)), NOW);
        assertThat(area.payOnDelivery()).containsExactly(PaymentMethod.PIX, PaymentMethod.CASH);
    }

    @Test
    void theFeeComesFromTheFirstBandThatReaches() {
        DeliveryArea area = area(true, ORIGIN, List.of(band(5000, 900), band(2000, 500), band(8000, 0)));
        assertThat(area.bands()).extracting(DeliveryFeeBand::upToMeters).containsExactly(2000, 5000, 8000);
        assertThat(area.feeFor(0)).contains(Money.ofCents(500));
        assertThat(area.feeFor(2000)).contains(Money.ofCents(500));
        assertThat(area.feeFor(2001)).contains(Money.ofCents(900));
        // Taxa zero é entrega grátis, e não "fora da área".
        assertThat(area.feeFor(7999)).contains(Money.ZERO);
        assertThat(area.feeFor(8001)).isEmpty();
        assertThat(area.reachMeters()).isEqualTo(8000);
    }

    @Test
    void withoutDeliveringThereIsNoFeeEvenWithBands() {
        DeliveryArea area = area(false, ORIGIN, List.of(band(2000, 500)));
        assertThat(area.feeFor(100)).isEmpty();
    }

    @Test
    void deliveringNeedsTheOriginAndABand() {
        assertThatThrownBy(() -> area(true, null, List.of(band(2000, 500))))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("de onde o motoboy sai");
        assertThatThrownBy(() -> area(true, ORIGIN, List.of()))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("pelo menos uma faixa");
        // Sem entregar, dá para guardar a área pela metade.
        assertThat(area(false, null, List.of(band(2000, 500))).bands()).hasSize(1);
    }

    @Test
    void bandsCannotRepeatNorPassTheLimit() {
        assertThatThrownBy(() -> area(false, ORIGIN, List.of(band(2000, 500), band(2000, 700))))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("mesma distância");
        List<DeliveryFeeBand> eleven = IntStream.rangeClosed(1, 11).mapToObj(i -> band(i * 1000, 100)).toList();
        assertThatThrownBy(() -> area(false, ORIGIN, eleven))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("10 faixas");
        assertThatThrownBy(() -> band(50, 100)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> band(50_001, 100)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> band(2000, 20_001)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void movingTheOriginIsNoticed() {
        DeliveryArea before = area(true, ORIGIN, List.of(band(2000, 500)));
        assertThat(before.update(true, ORIGIN, List.of(band(3000, 600)), Money.ZERO, Set.of(PaymentMethod.PIX), NOW)
                .originChangedFrom(before)).isFalse();
        assertThat(before.update(true, new GeoPoint(-23.56, -46.64), before.bands(), Money.ZERO,
                Set.of(PaymentMethod.PIX), NOW).originChangedFrom(before))
                .isTrue();
        assertThat(DeliveryArea.defaults(SAKURA, NOW).update(true, ORIGIN, before.bands(), Money.ZERO,
                Set.of(PaymentMethod.PIX), NOW)
                .originChangedFrom(DeliveryArea.defaults(SAKURA, NOW))).isTrue();
    }

    @Test
    void theMinimumAndThePaymentsOnDelivery() {
        DeliveryArea area = DeliveryArea.defaults(SAKURA, NOW).update(true, ORIGIN, List.of(band(2000, 500)),
                Money.ofCents(3000), Set.of(PaymentMethod.CASH), NOW);
        assertThat(area.belowMinimum(Money.ofCents(2990))).isTrue();
        assertThat(area.belowMinimum(Money.ofCents(3000))).isFalse();
        assertThat(area.payOnDelivery()).containsExactly(PaymentMethod.CASH);
        // Um restaurante novo aceita as três, sem mínimo.
        assertThat(DeliveryArea.defaults(SAKURA, NOW).payOnDelivery()).hasSize(3);
        assertThat(DeliveryArea.defaults(SAKURA, NOW).minimumOrder()).isEqualTo(Money.ZERO);
        assertThatThrownBy(() -> DeliveryArea.defaults(SAKURA, NOW).update(true, ORIGIN, List.of(band(2000, 500)),
                Money.ZERO, Set.of(), NOW))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("forma de pagamento na entrega");
        assertThatThrownBy(() -> DeliveryArea.defaults(SAKURA, NOW).update(false, null, List.of(),
                Money.ofCents(100_001), Set.of(), NOW))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("pedido mínimo");
    }
}
