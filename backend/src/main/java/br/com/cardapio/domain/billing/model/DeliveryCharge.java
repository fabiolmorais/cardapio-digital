package br.com.cardapio.domain.billing.model;

import br.com.cardapio.domain.shared.model.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * O valor do delivery num período (ADR 0017): cada pedido aceito pela tarifa do dia, e o mínimo do
 * período se o delivery esteve ligado em algum momento; paga-se o maior dos dois. O teste grátis não
 * é cobrado. O mínimo é inteiro num período de um mês; num período diferente (o primeiro, o da troca
 * do dia ou o que termina o teste grátis), é proporcional aos dias, sobre 30.
 * <p>
 * O script {@code docs/operacao/cobrar-delivery.sql} faz a mesma conta no fechamento.
 *
 * @param orders       os pedidos aceitos no período cobrado
 * @param ordersAmount a soma dos pedidos, cada um pela tarifa do dia
 * @param minimum      o mínimo do período (zero se o delivery não esteve ligado)
 * @param amount       o maior dos dois
 */
public record DeliveryCharge(int orders, Money ordersAmount, Money minimum, Money amount) {

    private static final long MONTH_SECONDS = Duration.ofDays(30).toSeconds();

    public static final DeliveryCharge NOTHING = new DeliveryCharge(0, Money.ZERO, Money.ZERO, Money.ZERO);

    public DeliveryCharge {
        Objects.requireNonNull(ordersAmount, "valor dos pedidos é obrigatório");
        Objects.requireNonNull(minimum, "mínimo é obrigatório");
        Objects.requireNonNull(amount, "valor é obrigatório");
    }

    /**
     * @param periodStart   o início do período
     * @param periodEnd     o fim do período
     * @param trialEndsAt   o fim do teste grátis (o que vem antes não é cobrado)
     * @param acceptedByDay os pedidos aceitos em cada dia (no fuso do restaurante), já sem o teste grátis
     * @param switchedOn    se o delivery esteve ligado em algum momento da parte cobrada do período
     * @param deliveryPlan  se o restaurante está no plano Delivery (sem salão)
     */
    public static DeliveryCharge of(Instant periodStart, Instant periodEnd, Instant trialEndsAt,
                                    Map<LocalDate, Integer> acceptedByDay, boolean switchedOn,
                                    boolean deliveryPlan, List<DeliveryTariff> tariffs, ZoneId zone) {
        Instant billedFrom = billedFrom(periodStart, trialEndsAt);
        if (!billedFrom.isBefore(periodEnd)) {
            return NOTHING;
        }
        int orders = 0;
        Money ordersAmount = Money.ZERO;
        for (Map.Entry<LocalDate, Integer> day : acceptedByDay.entrySet()) {
            orders += day.getValue();
            ordersAmount = ordersAmount.plus(DeliveryTariff.validOn(tariffs, day.getKey()).perOrder()
                    .times(day.getValue()));
        }
        Money minimum = Money.ZERO;
        if (switchedOn) {
            LocalDate lastDay = periodEnd.atZone(zone).toLocalDate().minusDays(1);
            Money full = DeliveryTariff.validOn(tariffs, lastDay).minimum(deliveryPlan);
            minimum = fullMonth(periodStart, periodEnd, billedFrom, zone) ? full
                    : proportional(full, Duration.between(billedFrom, periodEnd));
        }
        return new DeliveryCharge(orders, ordersAmount, minimum,
                ordersAmount.compareTo(minimum) >= 0 ? ordersAmount : minimum);
    }

    /** O início da parte cobrada: depois do teste grátis. */
    public static Instant billedFrom(Instant periodStart, Instant trialEndsAt) {
        return trialEndsAt != null && trialEndsAt.isAfter(periodStart) ? trialEndsAt : periodStart;
    }

    private static boolean fullMonth(Instant start, Instant end, Instant billedFrom, ZoneId zone) {
        var local = start.atZone(zone);
        return billedFrom.equals(start)
                && local.toLocalTime().equals(LocalTime.MIDNIGHT)
                && local.toLocalDate().plusMonths(1).equals(end.atZone(zone).toLocalDate());
    }

    private static Money proportional(Money full, Duration billed) {
        long cents = BigDecimal.valueOf(full.cents())
                .multiply(BigDecimal.valueOf(billed.toSeconds()))
                .divide(BigDecimal.valueOf(MONTH_SECONDS), 0, RoundingMode.HALF_UP)
                .longValueExact();
        return Money.ofCents(Math.min(cents, full.cents()));
    }
}
