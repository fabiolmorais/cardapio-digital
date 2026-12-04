package br.com.cardapio.adapter.in.web.billing;

import br.com.cardapio.application.port.in.billing.DeliveryBillingOverview;
import br.com.cardapio.application.port.in.billing.DeliveryInvoiceView;
import br.com.cardapio.domain.billing.model.DeliveryCharge;
import br.com.cardapio.domain.billing.model.InvoiceStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliveryBilling", description = """
        A cobrança do delivery (R$ por pedido aceito, com mínimo por período): o período aberto, a estimativa até
        agora e se há fatura vencida. Valores em centavos.""")
record DeliveryBillingResponse(
        @Schema(requiredMode = REQUIRED, description = "O dia do fechamento da fatura (1 a 28)") int billingDay,
        @Schema(requiredMode = REQUIRED, nullable = true,
                description = "O dia escolhido que vale a partir do próximo fechamento; null sem troca")
        Integer nextBillingDay,
        @Schema(requiredMode = REQUIRED, nullable = true, description = "Início do período aberto; null se o delivery nunca foi ligado")
        Instant periodStart,
        @Schema(requiredMode = REQUIRED, nullable = true, description = "Fechamento do período aberto")
        Instant periodEnd,
        @Schema(requiredMode = REQUIRED, description = "Está no teste grátis agora: os pedidos até o fim dele não são cobrados")
        boolean trial,
        @Schema(requiredMode = REQUIRED, nullable = true, description = "A cobrança do período até agora")
        Charge estimate,
        @Schema(requiredMode = REQUIRED, description = "O preço por pedido aceito, hoje") long pricePerOrderCents,
        @Schema(requiredMode = REQUIRED, description = "O mínimo de um período inteiro, hoje") long minimumCents,
        @Schema(requiredMode = REQUIRED, description = "Há fatura vencida: o link de delivery não aceita pedidos")
        boolean overdue) {

    @Schema(name = "DeliveryCharge", description = "Os pedidos aceitos, o mínimo e o valor (o maior dos dois)")
    record Charge(
            @Schema(requiredMode = REQUIRED) int orders,
            @Schema(requiredMode = REQUIRED) long ordersCents,
            @Schema(requiredMode = REQUIRED, description = "Zero se o delivery não esteve ligado") long minimumCents,
            @Schema(requiredMode = REQUIRED) long amountCents) {

        static Charge from(DeliveryCharge c) {
            return new Charge(c.orders(), c.ordersAmount().cents(), c.minimum().cents(), c.amount().cents());
        }
    }

    @Schema(name = "DeliveryInvoice", description = "Uma fatura fechada do delivery")
    record Invoice(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED) Instant periodStart,
            @Schema(requiredMode = REQUIRED) Instant periodEnd,
            @Schema(requiredMode = REQUIRED) int orders,
            @Schema(requiredMode = REQUIRED) long ordersCents,
            @Schema(requiredMode = REQUIRED) long minimumCents,
            @Schema(requiredMode = REQUIRED) long amountCents,
            @Schema(requiredMode = REQUIRED, description = "O vencimento, no calendário do restaurante") LocalDate dueDate,
            @Schema(requiredMode = REQUIRED, nullable = true) Instant paidAt,
            @Schema(requiredMode = REQUIRED, description = "OPEN: dentro do vencimento · OVERDUE: vencida · PAID: paga")
            InvoiceStatus status) {

        static Invoice from(DeliveryInvoiceView view) {
            var i = view.invoice();
            return new Invoice(i.id(), i.periodStart(), i.periodEnd(), i.orders(), i.ordersAmount().cents(),
                    i.minimum().cents(), i.amount().cents(), i.dueDate(), i.paidAt(), view.status());
        }
    }

    static DeliveryBillingResponse from(DeliveryBillingOverview o) {
        return new DeliveryBillingResponse(o.billingDay(), o.nextBillingDay(), o.periodStart(), o.periodEnd(),
                o.trial(), o.estimate() == null ? null : Charge.from(o.estimate()), o.tariff().perOrder().cents(),
                o.tariff().minimum(o.deliveryPlan()).cents(), o.overdue());
    }
}
