package br.com.cardapio.domain.billing.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliveryBillingCycleTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(SP).toInstant();
    }

    @Test
    void theFirstPeriodClosesOnTheNextClosingDay() {
        DeliveryBillingCycle cycle = DeliveryBillingCycle.notStarted().changeDay(5).start(at("2026-12-04T14:30"));
        assertThat(cycle.periodEnd(SP)).contains(at("2026-12-05T00:00"));

        DeliveryBillingCycle onTheDay = DeliveryBillingCycle.notStarted().changeDay(4).start(at("2026-12-04T14:30"));
        assertThat(onTheDay.periodEnd(SP)).contains(at("2027-01-04T00:00"));
    }

    @Test
    void afterAClosingThePeriodIsAMonth() {
        DeliveryBillingCycle cycle = new DeliveryBillingCycle(28, null, at("2027-01-28T00:00"));
        assertThat(cycle.periodEnd(SP)).contains(at("2027-02-28T00:00"));
    }

    @Test
    void notStartedHasNoPeriodAndStartingTwiceKeepsTheFirst() {
        assertThat(DeliveryBillingCycle.notStarted().periodEnd(SP)).isEmpty();
        DeliveryBillingCycle started = DeliveryBillingCycle.notStarted().start(at("2026-12-04T10:00"));
        assertThat(started.start(at("2026-12-20T10:00")).periodStart()).isEqualTo(at("2026-12-04T10:00"));
    }

    @Test
    void changingTheDayWaitsForTheNextClosing() {
        DeliveryBillingCycle cycle = new DeliveryBillingCycle(1, null, at("2026-12-01T00:00"));
        DeliveryBillingCycle changed = cycle.changeDay(10);
        assertThat(changed.billingDay()).isEqualTo(1);
        assertThat(changed.nextBillingDay()).isEqualTo(10);
        assertThat(changed.upcomingDay()).isEqualTo(10);
        assertThat(changed.periodEnd(SP)).contains(at("2027-01-01T00:00"));
        // Voltar ao dia de agora desfaz a troca.
        assertThat(changed.changeDay(1).nextBillingDay()).isNull();
        // Antes de ligar o delivery, vale na hora.
        assertThat(DeliveryBillingCycle.notStarted().changeDay(10).billingDay()).isEqualTo(10);
    }

    @Test
    void theDayGoesFrom1To28() {
        assertThatThrownBy(() -> DeliveryBillingCycle.notStarted().changeDay(29))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeliveryBillingCycle(0, null, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
