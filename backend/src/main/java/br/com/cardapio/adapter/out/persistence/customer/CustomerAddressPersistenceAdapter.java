package br.com.cardapio.adapter.out.persistence.customer;

import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.AddressLines;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.PostalCode;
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
 * Os endereços de entrega dos clientes, em SQL. Nativa: o restaurante (e o cliente) vão em todo WHERE,
 * que é a barreira entre restaurantes. A exceção é a tarefa de retenção dos pinos, que só apaga
 * coordenadas vencidas de todos e não devolve nada.
 */
@Component
class CustomerAddressPersistenceAdapter implements CustomerAddressPort {

    private final JdbcClient jdbc;

    CustomerAddressPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CustomerAddress> findActive(EstablishmentId establishmentId, CustomerId customerId) {
        return jdbc.sql("""
                        SELECT * FROM customer_address
                         WHERE establishment_id = :establishmentId AND customer_id = :customerId AND active
                         ORDER BY last_used_at DESC, created_at DESC
                        """)
                .param("establishmentId", establishmentId.value())
                .param("customerId", customerId.value())
                .query(CustomerAddressPersistenceAdapter::address)
                .list();
    }

    @Override
    public Optional<CustomerAddress> find(EstablishmentId establishmentId, CustomerId customerId,
                                          CustomerAddressId id) {
        return jdbc.sql("""
                        SELECT * FROM customer_address
                         WHERE establishment_id = :establishmentId AND customer_id = :customerId AND id = :id
                           AND active
                        """)
                .param("establishmentId", establishmentId.value())
                .param("customerId", customerId.value())
                .param("id", id.value())
                .query(CustomerAddressPersistenceAdapter::address)
                .optional();
    }

    @Override
    public void save(CustomerAddress a) {
        AddressLines l = a.lines();
        jdbc.sql("""
                        INSERT INTO customer_address (id, establishment_id, customer_id, postal_code, street, number,
                                                      complement, neighborhood, city, state, reference, latitude,
                                                      longitude, pin_confirmed_at, route_distance_m, active,
                                                      created_at, last_used_at)
                        VALUES (:id, :establishmentId, :customerId, :postalCode, :street, :number, :complement,
                                :neighborhood, :city, :state, :reference, :latitude, :longitude, :pinConfirmedAt,
                                :routeDistance, :active, :createdAt, :lastUsedAt)
                        ON CONFLICT (id) DO UPDATE
                           SET latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude,
                               pin_confirmed_at = EXCLUDED.pin_confirmed_at,
                               route_distance_m = EXCLUDED.route_distance_m, active = EXCLUDED.active,
                               last_used_at = EXCLUDED.last_used_at
                         WHERE customer_address.establishment_id = EXCLUDED.establishment_id
                           AND customer_address.customer_id = EXCLUDED.customer_id
                        """)
                .param("id", a.id().value())
                .param("establishmentId", a.establishmentId().value())
                .param("customerId", a.customerId().value())
                .param("postalCode", l.postalCode().value())
                .param("street", l.street())
                .param("number", l.number())
                .param("complement", l.complement())
                .param("neighborhood", l.neighborhood())
                .param("city", l.city())
                .param("state", l.state())
                .param("reference", l.reference())
                .param("latitude", a.pin() == null ? null : a.pin().latitude())
                .param("longitude", a.pin() == null ? null : a.pin().longitude())
                .param("pinConfirmedAt", utc(a.pinConfirmedAt()))
                .param("routeDistance", a.routeDistanceMeters())
                .param("active", a.active())
                .param("createdAt", utc(a.createdAt()))
                .param("lastUsedAt", utc(a.lastUsedAt()))
                .update();
    }

    @Override
    public int clearRouteDistances(EstablishmentId establishmentId) {
        return jdbc.sql("""
                        UPDATE customer_address SET route_distance_m = NULL
                         WHERE establishment_id = :establishmentId AND route_distance_m IS NOT NULL
                        """)
                .param("establishmentId", establishmentId.value())
                .update();
    }

    @Override
    public int forgetPinsConfirmedBefore(Instant cutoff) {
        return jdbc.sql("""
                        UPDATE customer_address
                           SET latitude = NULL, longitude = NULL, pin_confirmed_at = NULL, route_distance_m = NULL
                         WHERE pin_confirmed_at < :cutoff
                        """)
                .param("cutoff", utc(cutoff))
                .update();
    }

    private static CustomerAddress address(ResultSet rs, int row) throws SQLException {
        double latitude = rs.getDouble("latitude");
        GeoPoint pin = rs.wasNull() ? null : new GeoPoint(latitude, rs.getDouble("longitude"));
        int distance = rs.getInt("route_distance_m");
        Integer routeDistance = rs.wasNull() ? null : distance;
        return new CustomerAddress(new CustomerAddressId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new CustomerId(rs.getObject("customer_id", UUID.class)),
                new AddressLines(new PostalCode(rs.getString("postal_code")), rs.getString("street"),
                        rs.getString("number"), rs.getString("complement"), rs.getString("neighborhood"),
                        rs.getString("city"), rs.getString("state"), rs.getString("reference")),
                pin, instant(rs, "pin_confirmed_at"), routeDistance, rs.getBoolean("active"),
                instant(rs, "created_at"), instant(rs, "last_used_at"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
