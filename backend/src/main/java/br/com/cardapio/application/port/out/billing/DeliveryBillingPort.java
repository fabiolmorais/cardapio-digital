package br.com.cardapio.application.port.out.billing;

import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.billing.model.DeliveryBillingCycle;
import br.com.cardapio.domain.billing.model.DeliveryInvoice;
import br.com.cardapio.domain.billing.model.DeliveryTariff;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A cobrança do delivery (ADR 0017): o ciclo, o histórico de liga e desliga, as tarifas e as faturas. */
public interface DeliveryBillingPort {

    Optional<DeliveryBillingCycle> find(EstablishmentId establishmentId);

    void save(EstablishmentId establishmentId, DeliveryBillingCycle cycle);

    /** Registra que o delivery foi ligado ou desligado. */
    void recordSwitch(EstablishmentId establishmentId, boolean enabled, Instant at);

    /** O delivery esteve ligado em algum momento entre from (incluído) e to (excluído)? */
    boolean switchedOnDuring(EstablishmentId establishmentId, Instant from, Instant to);

    /** Os pedidos aceitos entre from (incluído) e to (excluído), contados por dia no fuso dado. */
    Map<LocalDate, Integer> acceptedByDay(EstablishmentId establishmentId, Instant from, Instant to, ZoneId zone);

    List<DeliveryTariff> tariffs();

    /** As faturas fechadas, da mais recente para a mais antiga. */
    ResultPage<DeliveryInvoice> invoices(EstablishmentId establishmentId, PageQuery query);

    /** Há fatura sem pagamento que venceu antes deste dia? */
    boolean hasOverdueInvoice(EstablishmentId establishmentId, LocalDate today);
}
