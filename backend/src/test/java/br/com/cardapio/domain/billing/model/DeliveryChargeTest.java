package br.com.cardapio.domain.billing.model;

import br.com.cardapio.domain.shared.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryChargeTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final List<DeliveryTariff> TARIFFS = List.of(
            new DeliveryTariff(LocalDate.parse("2026-01-01"), Money.ofCents(49), Money.ofCents(2990),
                    Money.ofCents(11990)),
            new DeliveryTariff(LocalDate.parse("2027-01-15"), Money.ofCents(59), Money.ofCents(3990),
                    Money.ofCents(12990)));
    private static final Instant LONG_AGO = at("2026-01-01T00:00");

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(SP).toInstant();
    }

    @Test
    void aFullMonthPaysTheLargerOfOrdersAndMinimum() {
        DeliveryCharge few = DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"), LONG_AGO,
                Map.of(LocalDate.parse("2026-10-10"), 2), true, false, TARIFFS, SP);
        assertThat(few).isEqualTo(new DeliveryCharge(2, Money.ofCents(98), Money.ofCents(2990), Money.ofCents(2990)));

        DeliveryCharge many = DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"), LONG_AGO,
                Map.of(LocalDate.parse("2026-10-10"), 100), true, false, TARIFFS, SP);
        assertThat(many.amount()).isEqualTo(Money.ofCents(4900));
    }

    @Test
    void theDeliveryPlanHasItsOwnMinimum() {
        DeliveryCharge charge = DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"), LONG_AGO,
                Map.of(), true, true, TARIFFS, SP);
        assertThat(charge.minimum()).isEqualTo(Money.ofCents(11990));
    }

    @Test
    void withoutTheDeliveryOnThereIsNoMinimum() {
        DeliveryCharge charge = DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"), LONG_AGO,
                Map.of(), false, false, TARIFFS, SP);
        assertThat(charge).isEqualTo(DeliveryCharge.NOTHING);
    }

    @Test
    void aShorterPeriodPaysTheMinimumByTheDays() {
        // De 15/09 às 10h até 01/10: 15 dias e 14 horas = 1.346.400 s; 2990 × 1.346.400 / 2.592.000 = 1.553,15.
        DeliveryCharge charge = DeliveryCharge.of(at("2026-09-15T10:00"), at("2026-10-01T00:00"), LONG_AGO,
                Map.of(), true, false, TARIFFS, SP);
        assertThat(charge.minimum()).isEqualTo(Money.ofCents(1553));
    }

    @Test
    void theFreeTrialIsNotCharged() {
        // O teste acaba em 16/10: a parte cobrada tem 16 dias.
        DeliveryCharge charge = DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"),
                at("2026-10-16T00:00"), Map.of(), true, false, TARIFFS, SP);
        assertThat(charge.minimum()).isEqualTo(Money.ofCents(Math.round(2990 * 16 / 30.0)));
        // Tudo no teste: nada.
        assertThat(DeliveryCharge.of(at("2026-10-01T00:00"), at("2026-11-01T00:00"), at("2026-11-05T00:00"),
                Map.of(), true, false, TARIFFS, SP)).isEqualTo(DeliveryCharge.NOTHING);
    }

    @Test
    void eachOrderPaysTheTariffOfItsDayAndTheMinimumIsTheLastDays() {
        DeliveryCharge charge = DeliveryCharge.of(at("2027-01-01T00:00"), at("2027-02-01T00:00"), LONG_AGO,
                Map.of(LocalDate.parse("2027-01-10"), 100, LocalDate.parse("2027-01-20"), 100), true, false,
                TARIFFS, SP);
        assertThat(charge.ordersAmount()).isEqualTo(Money.ofCents(100 * 49 + 100 * 59));
        assertThat(charge.minimum()).isEqualTo(Money.ofCents(3990));
    }

    @Test
    void thereIsAlwaysATariff() {
        assertThatThrownBy(() -> DeliveryTariff.validOn(TARIFFS, LocalDate.parse("2025-12-31")))
                .isInstanceOf(IllegalStateException.class);
    }
}
