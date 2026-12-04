package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.application.port.out.delivery.DeliveryTripPort;
import br.com.cardapio.application.port.out.delivery.DeliveryTripView;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTrip;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;
import br.com.cardapio.domain.delivery.model.DeliveryTripStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** As viagens dos entregadores, em SQL, como os pedidos de delivery: o restaurante vai em todo WHERE. */
@Component
class DeliveryTripPersistenceAdapter implements DeliveryTripPort {

    private final JdbcClient jdbc;

    DeliveryTripPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean insert(DeliveryTrip trip) {
        // O índice único parcial (um entregador na rua por vez) decide quem chegou primeiro.
        int inserted = jdbc.sql("""
                        INSERT INTO delivery_trip (id, establishment_id, courier_id, assembled_by, status,
                                                   dispatched_at, finished_at)
                        VALUES (:id, :establishmentId, :courierId, :assembledBy, :status, :dispatchedAt, :finishedAt)
                        ON CONFLICT (courier_id) WHERE status = 'OUT' DO NOTHING
                        """)
                .param("id", trip.id().value())
                .param("establishmentId", trip.establishmentId().value())
                .param("courierId", trip.courierId().value())
                .param("assembledBy", trip.assembledBy().value())
                .param("status", trip.status().name())
                .param("dispatchedAt", utc(trip.dispatchedAt()))
                .param("finishedAt", utc(trip.finishedAt()))
                .update();
        if (inserted == 0) {
            return false;
        }
        int position = 1;
        for (DeliveryOrderId stop : trip.stops()) {
            jdbc.sql("""
                            INSERT INTO delivery_trip_stop (trip_id, delivery_order_id, establishment_id, position)
                            VALUES (:tripId, :orderId, :establishmentId, :position)
                            """)
                    .param("tripId", trip.id().value())
                    .param("orderId", stop.value())
                    .param("establishmentId", trip.establishmentId().value())
                    .param("position", position++)
                    .update();
        }
        return true;
    }

    @Override
    public Optional<DeliveryTrip> lockOutByStop(EstablishmentId establishmentId, DeliveryOrderId stop) {
        Optional<UUID> tripId = jdbc.sql("""
                        SELECT t.id FROM delivery_trip t
                          JOIN delivery_trip_stop s ON s.trip_id = t.id AND s.establishment_id = t.establishment_id
                         WHERE s.delivery_order_id = :orderId AND t.establishment_id = :establishmentId
                           AND t.status = 'OUT'
                           FOR UPDATE OF t
                        """)
                .param("orderId", stop.value())
                .param("establishmentId", establishmentId.value())
                .query(UUID.class)
                .optional();
        return tripId.map(id -> load(establishmentId, id));
    }

    @Override
    public boolean finish(DeliveryTrip finished) {
        return jdbc.sql("""
                        UPDATE delivery_trip SET status = :status, finished_at = :finishedAt
                         WHERE id = :id AND establishment_id = :establishmentId AND status = 'OUT'
                        """)
                .param("status", finished.status().name())
                .param("finishedAt", utc(finished.finishedAt()))
                .param("id", finished.id().value())
                .param("establishmentId", finished.establishmentId().value())
                .update() == 1;
    }

    @Override
    public List<DeliveryTripView> findOut(EstablishmentId establishmentId) {
        // As viagens e as paradas numa consulta só, na ordem das viagens e das paradas.
        record Row(UUID tripId, String courierName, DeliveryTrip head, DeliveryTripView.Stop stop) {
        }
        List<Row> rows = jdbc.sql("""
                        SELECT t.*, u.name AS courier_name, s.delivery_order_id, o.number, c.name AS customer_name,
                               d.status AS order_status, d.finished_at AS order_finished_at
                          FROM delivery_trip t
                          JOIN membership m ON m.id = t.courier_id AND m.establishment_id = t.establishment_id
                          JOIN app_user u ON u.id = m.user_id
                          JOIN delivery_trip_stop s ON s.trip_id = t.id AND s.establishment_id = t.establishment_id
                          JOIN delivery_order d ON d.id = s.delivery_order_id AND d.establishment_id = t.establishment_id
                          JOIN customer_order o ON o.id = d.order_id AND o.establishment_id = t.establishment_id
                          JOIN customer c ON c.id = d.customer_id AND c.establishment_id = t.establishment_id
                         WHERE t.establishment_id = :establishmentId AND t.status = 'OUT'
                         ORDER BY t.dispatched_at, t.id, s.position
                        """)
                .param("establishmentId", establishmentId.value())
                .query((rs, n) -> {
                    DeliveryOrderId stopId = new DeliveryOrderId(rs.getObject("delivery_order_id", UUID.class));
                    return new Row(rs.getObject("id", UUID.class), rs.getString("courier_name"),
                            trip(rs, List.of(stopId)), new DeliveryTripView.Stop(stopId, rs.getInt("number"),
                            rs.getString("customer_name"), DeliveryStatus.valueOf(rs.getString("order_status")),
                            instant(rs, "order_finished_at")));
                })
                .list();
        Map<UUID, List<Row>> byTrip = new LinkedHashMap<>();
        rows.forEach(row -> byTrip.computeIfAbsent(row.tripId(), id -> new ArrayList<>()).add(row));
        return byTrip.values().stream().map(group -> {
            DeliveryTrip head = group.getFirst().head();
            DeliveryTrip trip = new DeliveryTrip(head.id(), head.establishmentId(), head.courierId(),
                    head.assembledBy(), group.stream().map(r -> r.stop().id()).toList(), head.status(),
                    head.dispatchedAt(), head.finishedAt());
            return new DeliveryTripView(trip, group.getFirst().courierName(), group.stream().map(Row::stop).toList());
        }).toList();
    }

    private DeliveryTrip load(EstablishmentId establishmentId, UUID id) {
        List<DeliveryOrderId> stops = jdbc.sql("""
                        SELECT delivery_order_id FROM delivery_trip_stop
                         WHERE trip_id = :id AND establishment_id = :establishmentId ORDER BY position
                        """)
                .param("id", id)
                .param("establishmentId", establishmentId.value())
                .query((rs, n) -> new DeliveryOrderId(rs.getObject(1, UUID.class)))
                .list();
        return jdbc.sql("SELECT * FROM delivery_trip WHERE id = :id AND establishment_id = :establishmentId")
                .param("id", id)
                .param("establishmentId", establishmentId.value())
                .query((rs, n) -> trip(rs, stops))
                .single();
    }

    private static DeliveryTrip trip(ResultSet rs, List<DeliveryOrderId> stops) throws SQLException {
        return new DeliveryTrip(new DeliveryTripId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new MembershipId(rs.getObject("courier_id", UUID.class)),
                new UserId(rs.getObject("assembled_by", UUID.class)), stops,
                DeliveryTripStatus.valueOf(rs.getString("status")), instant(rs, "dispatched_at"),
                instant(rs, "finished_at"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
