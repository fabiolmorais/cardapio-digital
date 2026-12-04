package br.com.cardapio.application.port.in.billing;

import br.com.cardapio.domain.billing.model.DeliveryInvoice;
import br.com.cardapio.domain.billing.model.InvoiceStatus;

/** Uma fatura fechada com a situação de hoje, no calendário do restaurante. */
public record DeliveryInvoiceView(DeliveryInvoice invoice, InvoiceStatus status) {
}
