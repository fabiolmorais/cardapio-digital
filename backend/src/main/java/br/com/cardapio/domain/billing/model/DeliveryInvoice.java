package br.com.cardapio.domain.billing.model;

import br.com.cardapio.domain.shared.model.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma fatura fechada do delivery (ADR 0017). Vence no dueDate, um dia do calendário do restaurante:
 * passado esse dia sem pagamento, ela está vencida.
 *
 * @param paidAt quando foi marcada como recebida (null se não foi)
 */
public record DeliveryInvoice(UUID id, Instant periodStart, Instant periodEnd, int orders, Money ordersAmount,
                              Money minimum, Money amount, LocalDate dueDate, Instant paidAt) {

    public DeliveryInvoice {
        Objects.requireNonNull(id, "id da fatura é obrigatório");
        Objects.requireNonNull(dueDate, "vencimento é obrigatório");
    }

    public InvoiceStatus status(LocalDate today) {
        if (paidAt != null) {
            return InvoiceStatus.PAID;
        }
        return today.isAfter(dueDate) ? InvoiceStatus.OVERDUE : InvoiceStatus.OPEN;
    }
}
