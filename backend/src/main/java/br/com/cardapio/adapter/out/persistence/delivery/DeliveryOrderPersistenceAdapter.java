package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.application.port.out.delivery.DeliveryBoardEntry;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Slug;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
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
    public Slug slugOf(EstablishmentId establishmentId) {
        return new Slug(jdbc.sql("SELECT slug FROM establishment WHERE id = :id")
                .param("id", establishmentId.value())
                .query(String.class)
                .single());
    }

    @Override
    public void insert(DeliveryOrder o) {
        // O pedido da comanda foi gravado pelo JPA na mesma transação: vai para o banco antes, senão a
        // chave estrangeira não o encontra.
        entityManager.flush();
        DeliveryDestination to = o.destination();
        jdbc.sql("""
                        INSERT INTO delivery_order (id, establishment_id, tab_id, order_id, customer_id, kind, status,
                                                    public_token, payment_method, change_for_cents, total_cents,
                                                    delivery_fee_cents, customer_address_id, address_text,
                                                    address_reference, latitude, longitude, distance_m,
                                                    prep_minutes, placed_at, accepted_at, ready_at, dispatched_at,
                                                    finished_at, refused_at, canceled_at, refusal_reason)
                        VALUES (:id, :establishmentId, :tabId, :orderId, :customerId, :kind, :status, :token, :payment,
                                :changeFor, :total, :fee, :addressId, :addressText, :addressReference, :latitude,
                                :longitude, :distance, :prepMinutes, :placedAt, :acceptedAt, :readyAt, :dispatchedAt,
                                :finishedAt, :refusedAt, :canceledAt, :refusalReason)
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
                .param("fee", o.deliveryFee().cents())
                .param("addressId", to == null || to.addressId() == null ? null : to.addressId().value())
                .param("addressText", to == null ? null : to.address())
                .param("addressReference", to == null ? null : to.reference())
                .param("latitude", to == null || to.point() == null ? null : to.point().latitude())
                .param("longitude", to == null || to.point() == null ? null : to.point().longitude())
                .param("distance", to == null ? null : to.distanceMeters())
                .param("prepMinutes", o.prepMinutes())
                .param("placedAt", utc(o.placedAt()))
                .param("acceptedAt", utc(o.acceptedAt()))
                .param("readyAt", utc(o.readyAt()))
                .param("dispatchedAt", utc(o.dispatchedAt()))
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

    @Override
    public Optional<DeliveryOrder> findById(EstablishmentId establishmentId, DeliveryOrderId id) {
        return jdbc.sql("SELECT * FROM delivery_order WHERE id = :id AND establishment_id = :establishmentId")
                .param("id", id.value())
                .param("establishmentId", establishmentId.value())
                .query(DeliveryOrderPersistenceAdapter::order)
                .optional();
    }

    @Override
    public Optional<DeliveryOrder> findByOrder(EstablishmentId establishmentId, OrderId orderId) {
        return jdbc.sql("""
                        SELECT * FROM delivery_order
                         WHERE order_id = :orderId AND establishment_id = :establishmentId
                        """)
                .param("orderId", orderId.value())
                .param("establishmentId", establishmentId.value())
                .query(DeliveryOrderPersistenceAdapter::order)
                .optional();
    }

    @Override
    public boolean update(DeliveryOrder o, DeliveryStatus expectedStatus) {
        // As mudanças da cozinha (itens) foram gravadas pelo JPA na mesma transação.
        entityManager.flush();
        return jdbc.sql("""
                        UPDATE delivery_order
                           SET status = :status, prep_minutes = :prepMinutes, accepted_at = :acceptedAt,
                               ready_at = :readyAt, dispatched_at = :dispatchedAt, finished_at = :finishedAt,
                               refused_at = :refusedAt,
                               canceled_at = :canceledAt, refusal_reason = :refusalReason
                         WHERE id = :id AND establishment_id = :establishmentId AND status = :expected
                        """)
                .param("status", o.status().name())
                .param("prepMinutes", o.prepMinutes())
                .param("acceptedAt", utc(o.acceptedAt()))
                .param("readyAt", utc(o.readyAt()))
                .param("dispatchedAt", utc(o.dispatchedAt()))
                .param("finishedAt", utc(o.finishedAt()))
                .param("refusedAt", utc(o.refusedAt()))
                .param("canceledAt", utc(o.canceledAt()))
                .param("refusalReason", o.refusalReason())
                .param("id", o.id().value())
                .param("establishmentId", o.establishmentId().value())
                .param("expected", expectedStatus.name())
                .update() == 1;
    }

    @Override
    public List<DeliveryBoardEntry> findActive(EstablishmentId establishmentId) {
        return jdbc.sql("""
                        SELECT d.*, o.number, c.name AS customer_name, c.phone AS customer_phone,
                               (SELECT count(*) FROM delivery_order f
                                 WHERE f.establishment_id = d.establishment_id AND f.customer_id = d.customer_id
                                   AND f.status IN ('DELIVERED', 'PICKED_UP')) AS finished_orders
                          FROM delivery_order d
                          JOIN customer_order o ON o.id = d.order_id AND o.establishment_id = d.establishment_id
                          JOIN customer c ON c.id = d.customer_id AND c.establishment_id = d.establishment_id
                         WHERE d.establishment_id = :establishmentId
                           AND d.status IN ('RECEIVED', 'ACCEPTED', 'READY', 'OUT_FOR_DELIVERY')
                         ORDER BY d.placed_at, o.number
                         LIMIT :max
                        """)
                .param("establishmentId", establishmentId.value())
                .param("max", DeliveryOrderPort.MAX_ACTIVE)
                .query((rs, row) -> new DeliveryBoardEntry(order(rs, row), rs.getInt("number"),
                        rs.getString("customer_name"), rs.getString("customer_phone"), rs.getLong("finished_orders")))
                .list();
    }

    @Override
    public long countPlacedSince(EstablishmentId establishmentId, Instant since) {
        return jdbc.sql("""
                        SELECT count(*) FROM delivery_order
                         WHERE establishment_id = :establishmentId AND placed_at >= :since
                        """)
                .param("establishmentId", establishmentId.value())
                .param("since", utc(since))
                .query(Long.class)
                .single();
    }

    @Override
    public int forgetPointsPlacedBefore(Instant cutoff) {
        return jdbc.sql("""
                        UPDATE delivery_order SET latitude = NULL, longitude = NULL
                         WHERE latitude IS NOT NULL AND placed_at < :cutoff
                        """)
                .param("cutoff", utc(cutoff))
                .update();
    }

    private static DeliveryOrder order(ResultSet rs, int row) throws SQLException {
        long changeFor = rs.getLong("change_for_cents");
        Money change = rs.wasNull() ? null : Money.ofCents(changeFor);
        DeliveryDestination destination = null;
        String addressText = rs.getString("address_text");
        if (addressText != null) {
            UUID addressId = rs.getObject("customer_address_id", UUID.class);
            double latitude = rs.getDouble("latitude");
            GeoPoint point = rs.wasNull() ? null : new GeoPoint(latitude, rs.getDouble("longitude"));
            destination = new DeliveryDestination(addressId == null ? null : new CustomerAddressId(addressId),
                    addressText,
                    rs.getString("address_reference"), point, rs.getInt("distance_m"));
        }
        return new DeliveryOrder(new DeliveryOrderId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new TabId(rs.getObject("tab_id", UUID.class)), new OrderId(rs.getObject("order_id", UUID.class)),
                new CustomerId(rs.getObject("customer_id", UUID.class)), DeliveryKind.valueOf(rs.getString("kind")),
                DeliveryStatus.valueOf(rs.getString("status")), rs.getString("public_token"),
                PaymentMethod.valueOf(rs.getString("payment_method")), change,
                Money.ofCents(rs.getLong("total_cents")), Money.ofCents(rs.getLong("delivery_fee_cents")),
                destination, rs.getInt("prep_minutes"), instant(rs, "placed_at"),
                instant(rs, "accepted_at"), instant(rs, "ready_at"), instant(rs, "dispatched_at"),
                instant(rs, "finished_at"),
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
