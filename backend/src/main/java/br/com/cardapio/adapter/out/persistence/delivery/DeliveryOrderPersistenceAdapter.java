package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Slug;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.model.Money;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Os pedidos de delivery e o restaurante do link, em SQL. Nativa: o restaurante vai em todo WHERE,
 * menos nas duas buscas globais por natureza: o token da página do pedido e o slug do restaurante
 * (os dois únicos no sistema inteiro, e é deles que sai o restaurante).
 */
@Component
class DeliveryOrderPersistenceAdapter implements DeliveryOrderPort, StorefrontPort {

    private final JdbcClient jdbc;
    private final EntityManager entityManager;

    DeliveryOrderPersistenceAdapter(JdbcClient jdbc, EntityManager entityManager) {
        this.jdbc = jdbc;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<EstablishmentId> findActiveBySlug(Slug slug) {
        return jdbc.sql("SELECT id FROM establishment WHERE slug = :slug AND active")
                .param("slug", slug.value())
                .query(UUID.class)
                .optional()
                .map(EstablishmentId::new);
    }

    @Override
    public void insert(DeliveryOrder o) {
        // O pedido da comanda foi gravado pelo JPA na mesma transação: vai para o banco antes, senão a
        // chave estrangeira não o encontra.
        entityManager.flush();
        jdbc.sql("""
                        INSERT INTO delivery_order (id, establishment_id, tab_id, order_id, customer_id, kind, status,
                                                    public_token, payment_method, change_for_cents, total_cents,
                                                    prep_minutes, placed_at, accepted_at, ready_at, finished_at,
                                                    refused_at, canceled_at, refusal_reason)
                        VALUES (:id, :establishmentId, :tabId, :orderId, :customerId, :kind, :status, :token, :payment,
                                :changeFor, :total, :prepMinutes, :placedAt, :acceptedAt, :readyAt, :finishedAt,
                                :refusedAt, :canceledAt, :refusalReason)
                        """)
                .param("id", o.id().value())
                .param("establishmentId", o.establishmentId().value())
                .param("tabId", o.tabId().value())
                .param("orderId", o.orderId().value())
                .param("customerId", o.customerId().value())
                .param("kind", o.kind().name())
                .param("status", o.status().name())
                .param("token", o.publicToken())
                .param("payment", o.payment().name())
                .param("changeFor", o.changeFor() == null ? null : o.changeFor().cents())
                .param("total", o.total().cents())
                .param("prepMinutes", o.prepMinutes())
                .param("placedAt", utc(o.placedAt()))
                .param("acceptedAt", utc(o.acceptedAt()))
                .param("readyAt", utc(o.readyAt()))
                .param("finishedAt", utc(o.finishedAt()))
                .param("refusedAt", utc(o.refusedAt()))
                .param("canceledAt", utc(o.canceledAt()))
                .param("refusalReason", o.refusalReason())
                .update();
    }

    @Override
    public Optional<DeliveryOrder> findByToken(String publicToken) {
        return jdbc.sql("SELECT * FROM delivery_order WHERE public_token = :token")
                .param("token", publicToken)
                .query(DeliveryOrderPersistenceAdapter::order)
                .optional();
    }

    @Override
    public boolean hasFinishedOrder(EstablishmentId establishmentId, CustomerId customerId) {
        return jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM delivery_order
                                        WHERE establishment_id = :establishmentId AND customer_id = :customerId
                                          AND status IN ('DELIVERED', 'PICKED_UP'))
                        """)
                .param("establishmentId", establishmentId.value())
                .param("customerId", customerId.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public long countPlacedSince(EstablishmentId establishmentId, CustomerId customerId, Instant since) {
        return jdbc.sql("""
                        SELECT count(*) FROM delivery_order
                         WHERE establishment_id = :establishmentId AND customer_id = :customerId
                           AND placed_at > :since
                        """)
                .param("establishmentId", establishmentId.value())
                .param("customerId", customerId.value())
                .param("since", utc(since))
                .query(Long.class)
                .single();
    }

    private static DeliveryOrder order(ResultSet rs, int row) throws SQLException {
        long changeFor = rs.getLong("change_for_cents");
        Money change = rs.wasNull() ? null : Money.ofCents(changeFor);
        return new DeliveryOrder(new DeliveryOrderId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new TabId(rs.getObject("tab_id", UUID.class)), new OrderId(rs.getObject("order_id", UUID.class)),
                new CustomerId(rs.getObject("customer_id", UUID.class)), DeliveryKind.valueOf(rs.getString("kind")),
                DeliveryStatus.valueOf(rs.getString("status")), rs.getString("public_token"),
                PaymentMethod.valueOf(rs.getString("payment_method")), change,
                Money.ofCents(rs.getLong("total_cents")), rs.getInt("prep_minutes"), instant(rs, "placed_at"),
                instant(rs, "accepted_at"), instant(rs, "ready_at"), instant(rs, "finished_at"),
                instant(rs, "refused_at"), instant(rs, "canceled_at"), rs.getString("refusal_reason"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
