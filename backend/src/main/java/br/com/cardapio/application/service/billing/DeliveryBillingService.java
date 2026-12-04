package br.com.cardapio.application.service.billing;

import br.com.cardapio.application.port.in.billing.ChangeBillingDayUseCase;
import br.com.cardapio.application.port.in.billing.DeliveryBillingOverview;
import br.com.cardapio.application.port.in.billing.DeliveryInvoiceView;
import br.com.cardapio.application.port.in.billing.GetDeliveryBillingUseCase;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.billing.DeliveryBillingPort;
import br.com.cardapio.application.port.out.plan.CurrentSubscription;
import br.com.cardapio.application.port.out.plan.SubscriptionPort;
import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.billing.model.DeliveryBillingCycle;
import br.com.cardapio.domain.billing.model.DeliveryCharge;
import br.com.cardapio.domain.billing.model.DeliveryTariff;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** A cobrança do delivery na tela Assinatura (ADR 0017): a estimativa, o dia do fechamento e as faturas. */
public class DeliveryBillingService implements GetDeliveryBillingUseCase, ChangeBillingDayUseCase {

    /** O código do plano só de delivery, que tem o mínimo dele. */
    static final String DELIVERY_PLAN = "delivery";

    private final DeliveryBillingPort billing;
    private final SubscriptionPort subscriptions;
    private final EstablishmentTimeZonePort timeZones;
    private final Clock clock;

    public DeliveryBillingService(DeliveryBillingPort billing, SubscriptionPort subscriptions,
                                  EstablishmentTimeZonePort timeZones, Clock clock) {
        this.billing = billing;
        this.subscriptions = subscriptions;
        this.timeZones = timeZones;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryBillingOverview get(EstablishmentId establishmentId) {
        return overview(establishmentId, billing.find(establishmentId).orElseGet(DeliveryBillingCycle::notStarted));
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPage<DeliveryInvoiceView> invoices(EstablishmentId establishmentId, PageQuery query) {
        LocalDate today = clock.instant().atZone(timeZones.timeZoneOf(establishmentId)).toLocalDate();
        return billing.invoices(establishmentId, query).map(i -> new DeliveryInvoiceView(i, i.status(today)));
    }

    @Override
    @Transactional
    public DeliveryBillingOverview change(EstablishmentId establishmentId, int day) {
        DeliveryBillingCycle changed = billing.find(establishmentId).orElseGet(DeliveryBillingCycle::notStarted).changeDay(day);
        billing.save(establishmentId, changed);
        return overview(establishmentId, changed);
    }

    private DeliveryBillingOverview overview(EstablishmentId establishmentId, DeliveryBillingCycle cycle) {
        Instant now = clock.instant();
        ZoneId zone = timeZones.timeZoneOf(establishmentId);
        LocalDate today = now.atZone(zone).toLocalDate();
        CurrentSubscription subscription = subscriptions.find(establishmentId)
                .orElseThrow(() -> new IllegalStateException("restaurante sem assinatura"));
        boolean deliveryPlan = DELIVERY_PLAN.equals(subscription.plan().code());
        List<DeliveryTariff> tariffs = billing.tariffs();
        DeliveryTariff tariff = DeliveryTariff.validOn(tariffs, today);
        boolean overdue = billing.hasOverdueInvoice(establishmentId, today);
        if (!cycle.started()) {
            return new DeliveryBillingOverview(cycle.billingDay(), cycle.nextBillingDay(), null, null, false, null,
                    tariff, deliveryPlan, overdue);
        }
        Instant start = cycle.periodStart();
        Instant end = cycle.periodEnd(zone).orElseThrow();
        Instant trialEndsAt = subscription.subscription().trialEndsAt();
        Instant billedFrom = DeliveryCharge.billedFrom(start, trialEndsAt);
        // A estimativa conta até agora; o mínimo é o do período inteiro, como no fechamento.
        Instant until = now.isBefore(end) ? now : end;
        DeliveryCharge estimate = DeliveryCharge.of(start, end, trialEndsAt,
                billedFrom.isBefore(until) ? billing.acceptedByDay(establishmentId, billedFrom, until, zone)
                        : Map.of(),
                billedFrom.isBefore(until) && billing.switchedOnDuring(establishmentId, billedFrom, until),
                deliveryPlan, tariffs, zone);
        return new DeliveryBillingOverview(cycle.billingDay(), cycle.nextBillingDay(), start, end,
                billedFrom.isAfter(now), estimate, tariff, deliveryPlan, overdue);
    }
}
