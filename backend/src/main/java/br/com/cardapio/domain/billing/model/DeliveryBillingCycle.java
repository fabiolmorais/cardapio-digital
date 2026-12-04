package br.com.cardapio.domain.billing.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

/**
 * O ciclo da fatura do delivery de um restaurante (ADR 0017): o dia do fechamento, escolhido de 1 a
 * 28 para caber em todos os meses, e o início do período aberto. O período fecha à meia-noite do
 * próximo dia do fechamento, no fuso do restaurante. Mudar o dia no meio do período vale a partir do
 * próximo fechamento: o período da troca vai do fechamento antigo até o primeiro dia novo.
 *
 * @param nextBillingDay o dia escolhido que vale no próximo fechamento (null sem troca pendente)
 * @param periodStart    o início do período aberto (null enquanto o delivery nunca foi ligado)
 */
public record DeliveryBillingCycle(int billingDay, Integer nextBillingDay, Instant periodStart) {

    public static final int DEFAULT_DAY = 1;

    public DeliveryBillingCycle {
        requireDay(billingDay);
        if (nextBillingDay != null) {
            requireDay(nextBillingDay);
        }
    }

    /** O ciclo de quem ainda não ligou o delivery: fecha no dia 1. */
    public static DeliveryBillingCycle notStarted() {
        return new DeliveryBillingCycle(DEFAULT_DAY, null, null);
    }

    private static void requireDay(int day) {
        if (day < 1 || day > 28) {
            throw new IllegalArgumentException("O dia do fechamento vai de 1 a 28");
        }
    }

    public boolean started() {
        return periodStart != null;
    }

    /** Ligar o delivery pela primeira vez abre o primeiro período; depois, nada muda. */
    public DeliveryBillingCycle start(Instant now) {
        return started() ? this : new DeliveryBillingCycle(billingDay, nextBillingDay, now);
    }

    /** O dia escolhido pelo dono. Antes do primeiro período, vale na hora. */
    public DeliveryBillingCycle changeDay(int day) {
        requireDay(day);
        if (!started()) {
            return new DeliveryBillingCycle(day, null, null);
        }
        return new DeliveryBillingCycle(billingDay, day == billingDay ? null : day, periodStart);
    }

    /** O dia que vale a partir do próximo fechamento. */
    public int upcomingDay() {
        return nextBillingDay != null ? nextBillingDay : billingDay;
    }

    /** O fim do período aberto (vazio se ainda não começou). */
    public Optional<Instant> periodEnd(ZoneId zone) {
        if (!started()) {
            return Optional.empty();
        }
        LocalDate startDay = periodStart.atZone(zone).toLocalDate();
        LocalDate closing = startDay.withDayOfMonth(billingDay);
        if (!closing.isAfter(startDay)) {
            closing = startDay.plusMonths(1).withDayOfMonth(billingDay);
        }
        return Optional.of(closing.atStartOfDay(zone).toInstant());
    }
}
