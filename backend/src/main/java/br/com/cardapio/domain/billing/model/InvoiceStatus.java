package br.com.cardapio.domain.billing.model;

/** A situação de uma fatura do delivery. */
public enum InvoiceStatus {
    /** Fechada, dentro do vencimento. */
    OPEN,
    /** Venceu sem pagamento: o link de delivery para de aceitar pedidos. */
    OVERDUE,
    PAID
}
