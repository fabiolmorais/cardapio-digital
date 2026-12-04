package br.com.cardapio.domain.billing.model;

import br.com.cardapio.domain.shared.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryInvoiceTest {

    private static DeliveryInvoice invoice(Instant paidAt) {
        return new DeliveryInvoice(UUID.randomUUID(), Instant.parse("2026-10-01T03:00:00Z"),
                Instant.parse("2026-11-01T03:00:00Z"), 2, Money.ofCents(98), Money.ofCents(2990),
                Money.ofCents(2990), LocalDate.parse("2026-11-09"), paidAt);
    }

    @Test
    void itIsOverdueOnlyAfterTheDueDate() {
        assertThat(invoice(null).status(LocalDate.parse("2026-11-09"))).isEqualTo(InvoiceStatus.OPEN);
        assertThat(invoice(null).status(LocalDate.parse("2026-11-10"))).isEqualTo(InvoiceStatus.OVERDUE);
        assertThat(invoice(Instant.parse("2026-11-20T12:00:00Z")).status(LocalDate.parse("2026-11-30")))
                .isEqualTo(InvoiceStatus.PAID);
    }
}
