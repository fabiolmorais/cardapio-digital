package br.com.cardapio.adapter.out.persistence.billing;

import br.com.cardapio.application.port.out.billing.DeliveryBillingPort;
import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.billing.model.DeliveryBillingCycle;
import br.com.cardapio.domain.billing.model.DeliveryInvoice;
import br.com.cardapio.domain.billing.model.DeliveryTariff;
import br.com.cardapio.domain.shared.model.Money;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * A cobrança do delivery (ADR 0017), em SQL. Nativa: o restaurante vai em todo WHERE (é a barreira
 * entre restaurantes, já que o filtro do Hibernate não vale aqui). As tarifas são do sistema, e não de
 * um restaurante.
 */
@Component
class DeliveryBillingPersistenceAdapter implements DeliveryBillingPort {

    private final JdbcClient jdbc;

    DeliveryBillingPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<DeliveryBillingCycle> find(EstablishmentId establishmentId) {
        return jdbc.sql("""
                        SELECT billing_day, next_billing_day, period_start FROM delivery_billing
                         WHERE establishment_id = :establishmentId
                        """)
                .param("establishmentId", establishmentId.value())
                .query((rs, row) -> new DeliveryBillingCycle(rs.getInt("billing_day"),
                        rs.getObject("next_billing_day", Integer.class), instant(rs.getTimestamp("period_start"))))
                .optional();
    }

    @Override
    public void save(EstablishmentId establishmentId, DeliveryBillingCycle cycle) {
        jdbc.sql("""
                        INSERT INTO delivery_billing (id, establishment_id, billing_day, next_billing_day, period_start)
                        VALUES (:id, :establishmentId, :day, :nextDay, :periodStart)
                        ON CONFLICT (establishment_id) DO UPDATE
                           SET billing_day = EXCLUDED.billing_day,
                               next_billing_day = EXCLUDED.next_billing_day,
                               period_start = EXCLUDED.period_start
                        """)
                .param("id", UUID.randomUUID())
                .param("establishmentId", establishmentId.value())
                .param("day", cycle.billingDay())
                .param("nextDay", cycle.nextBillingDay())
                .param("periodStart", timestamp(cycle.periodStart()))
                .update();
    }

    @Override
    public void recordSwitch(EstablishmentId establishmentId, boolean enabled, Instant at) {
        jdbc.sql("""
                        INSERT INTO delivery_switch (id, establishment_id, enabled, switched_at)
                        VALUES (:id, :establishmentId, :enabled, :at)
                        """)
                .param("id", UUID.randomUUID())
                .param("establishmentId", establishmentId.value())
                .param("enabled", enabled)
                .param("at", timestamp(at))
                .update();
    }

    /** Ligado no início (a última troca antes dele foi ligar) ou ligado em algum momento depois. */
    @Override
    public boolean switchedOnDuring(EstablishmentId establishmentId, Instant from, Instant to) {
        return jdbc.sql("""
                        SELECT COALESCE((SELECT enabled FROM delivery_switch
                                          WHERE establishment_id = :establishmentId AND switched_at <= :from
                                          ORDER BY switched_at DESC LIMIT 1), FALSE)
                            OR EXISTS (SELECT 1 FROM delivery_switch
                                        WHERE establishment_id = :establishmentId AND enabled
                                          AND switched_at > :from AND switched_at < :to)
                        """)
                .param("establishmentId", establishmentId.value())
                .param("from", timestamp(from))
                .param("to", timestamp(to))
                .query(Boolean.class)
                .single();
    }

    @Override
    public Map<LocalDate, Integer> acceptedByDay(EstablishmentId establishmentId, Instant from, Instant to,
                                                 ZoneId zone) {
        Map<LocalDate, Integer> byDay = new TreeMap<>();
        jdbc.sql("""
                        SELECT (accepted_at AT TIME ZONE :zone)::date AS day, count(*) AS orders
                          FROM delivery_order
                         WHERE establishment_id = :establishmentId
                           AND accepted_at >= :from AND accepted_at < :to
                         GROUP BY 1
                        """)
                .param("zone", zone.getId())
                .param("establishmentId", establishmentId.value())
                .param("from", timestamp(from))
                .param("to", timestamp(to))
                .query((rs, row) -> byDay.put(rs.getObject("day", LocalDate.class), rs.getInt("orders")))
                .list();
        return byDay;
    }

    @Override
    public List<DeliveryTariff> tariffs() {
        return jdbc.sql("""
                        SELECT valid_from, price_per_order_cents, minimum_floor_plan_cents, minimum_delivery_plan_cents
                          FROM delivery_tariff ORDER BY valid_from
                        """)
                .query((rs, row) -> new DeliveryTariff(rs.getObject("valid_from", LocalDate.class),
                        Money.ofCents(rs.getLong("price_per_order_cents")),
                        Money.ofCents(rs.getLong("minimum_floor_plan_cents")),
                        Money.ofCents(rs.getLong("minimum_delivery_plan_cents"))))
                .list();
    }

    @Override
    public ResultPage<DeliveryInvoice> invoices(EstablishmentId establishmentId, PageQuery query) {
        List<DeliveryInvoice> content = jdbc.sql("""
                        SELECT * FROM delivery_invoice
                         WHERE establishment_id = :establishmentId
                         ORDER BY period_start DESC
                         LIMIT :limit OFFSET :offset
                        """)
                .param("establishmentId", establishmentId.value())
                .param("limit", query.size())
                .param("offset", (long) query.page() * query.size())
                .query((rs, row) -> new DeliveryInvoice(rs.getObject("id", UUID.class),
                        instant(rs.getTimestamp("period_start")), instant(rs.getTimestamp("period_end")),
                        rs.getInt("orders"), Money.ofCents(rs.getLong("orders_cents")),
                        Money.ofCents(rs.getLong("minimum_cents")), Money.ofCents(rs.getLong("amount_cents")),
                        rs.getObject("due_date", LocalDate.class), instant(rs.getTimestamp("paid_at"))))
                .list();
        long total = jdbc.sql("SELECT count(*) FROM delivery_invoice WHERE establishment_id = :establishmentId")
                .param("establishmentId", establishmentId.value())
                .query(Long.class)
                .single();
        return new ResultPage<>(content, query.page(), query.size(), total);
    }

    @Override
    public boolean hasOverdueInvoice(EstablishmentId establishmentId, LocalDate today) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM delivery_invoice
                                        WHERE establishment_id = :establishmentId
                                          AND paid_at IS NULL AND due_date < :today)
                        """)
                .param("establishmentId", establishmentId.value())
                .param("today", today)
                .query(Boolean.class)
                .single();
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
