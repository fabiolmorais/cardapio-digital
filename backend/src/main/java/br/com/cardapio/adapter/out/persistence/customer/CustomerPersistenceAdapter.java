package br.com.cardapio.adapter.out.persistence.customer;

import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.customer.PhoneVerificationPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.customer.model.CustomerSession;
import br.com.cardapio.domain.customer.model.CustomerSessionId;
import br.com.cardapio.domain.customer.model.PhoneVerification;
import br.com.cardapio.domain.customer.model.PhoneVerificationId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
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
 * Os clientes do delivery, os celulares identificados e os códigos, em SQL. Nativa: o restaurante vai
 * em todo WHERE (é a barreira entre restaurantes, já que o filtro do Hibernate não vale aqui).
 * O cliente anonimizado (telefone vazio) não é encontrado.
 */
@Component
class CustomerPersistenceAdapter implements CustomerPort, CustomerSessionPort, PhoneVerificationPort {

    private final JdbcClient jdbc;

    CustomerPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // --- Clientes

    @Override
    public Optional<Customer> findByPhone(EstablishmentId establishmentId, PhoneNumber phone) {
        return jdbc.sql("""
                        SELECT * FROM customer
                         WHERE establishment_id = :establishmentId AND phone = :phone
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .query(CustomerPersistenceAdapter::customer)
                .optional();
    }

    @Override
    public Optional<Customer> findById(EstablishmentId establishmentId, CustomerId id) {
        return jdbc.sql("""
                        SELECT * FROM customer
                         WHERE establishment_id = :establishmentId AND id = :id AND phone IS NOT NULL
                        """)
                .param("establishmentId", establishmentId.value())
                .param("id", id.value())
                .query(CustomerPersistenceAdapter::customer)
                .optional();
    }

    @Override
    public void save(Customer customer) {
        jdbc.sql("""
                        INSERT INTO customer (id, establishment_id, phone, name, created_at, last_seen_at)
                        VALUES (:id, :establishmentId, :phone, :name, :createdAt, :lastSeenAt)
                        ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, last_seen_at = EXCLUDED.last_seen_at
                        WHERE customer.establishment_id = EXCLUDED.establishment_id
                        """)
                .param("id", customer.id().value())
                .param("establishmentId", customer.establishmentId().value())
                .param("phone", customer.phone().value())
                .param("name", customer.name())
                .param("createdAt", utc(customer.createdAt()))
                .param("lastSeenAt", utc(customer.lastSeenAt()))
                .update();
    }

    private static Customer customer(ResultSet rs, int row) throws SQLException {
        return new Customer(new CustomerId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new PhoneNumber(rs.getString("phone")), rs.getString("name"), instant(rs, "created_at"),
                instant(rs, "last_seen_at"));
    }

    // --- Celulares identificados

    @Override
    public void insert(CustomerSession session) {
        jdbc.sql("""
                        INSERT INTO customer_session (id, establishment_id, customer_id, token_hash, created_at,
                                                      expires_at)
                        VALUES (:id, :establishmentId, :customerId, :tokenHash, :createdAt, :expiresAt)
                        """)
                .param("id", session.id().value())
                .param("establishmentId", session.establishmentId().value())
                .param("customerId", session.customerId().value())
                .param("tokenHash", session.tokenHash().value())
                .param("createdAt", utc(session.createdAt()))
                .param("expiresAt", utc(session.expiresAt()))
                .update();
    }

    @Override
    public Optional<CustomerSession> findByToken(EstablishmentId establishmentId, TokenHash tokenHash) {
        return jdbc.sql("""
                        SELECT * FROM customer_session
                         WHERE establishment_id = :establishmentId AND token_hash = :tokenHash
                        """)
                .param("establishmentId", establishmentId.value())
                .param("tokenHash", tokenHash.value())
                .query((rs, row) -> new CustomerSession(new CustomerSessionId(rs.getObject("id", UUID.class)),
                        new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                        new CustomerId(rs.getObject("customer_id", UUID.class)),
                        new TokenHash(rs.getString("token_hash")), instant(rs, "created_at"),
                        instant(rs, "expires_at")))
                .optional();
    }

    @Override
    public void delete(EstablishmentId establishmentId, TokenHash tokenHash) {
        jdbc.sql("DELETE FROM customer_session WHERE establishment_id = :establishmentId AND token_hash = :tokenHash")
                .param("establishmentId", establishmentId.value())
                .param("tokenHash", tokenHash.value())
                .update();
    }

    // --- Códigos

    @Override
    public void insert(PhoneVerification v) {
        jdbc.sql("""
                        INSERT INTO phone_verification (id, establishment_id, phone, name, code_hash, attempts,
                                                        created_at, expires_at, confirmed_at)
                        VALUES (:id, :establishmentId, :phone, :name, :codeHash, :attempts, :createdAt,
                                :expiresAt, :confirmedAt)
                        """)
                .param("id", v.id().value())
                .param("establishmentId", v.establishmentId().value())
                .param("phone", v.phone().value())
                .param("name", v.name())
                .param("codeHash", v.codeHash().value())
                .param("attempts", v.attempts())
                .param("createdAt", utc(v.createdAt()))
                .param("expiresAt", utc(v.expiresAt()))
                .param("confirmedAt", utc(v.confirmedAt()))
                .update();
    }

    @Override
    public Optional<PhoneVerification> findLatest(EstablishmentId establishmentId, PhoneNumber phone) {
        return jdbc.sql("""
                        SELECT * FROM phone_verification
                         WHERE establishment_id = :establishmentId AND phone = :phone
                         ORDER BY created_at DESC, id
                         LIMIT 1
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .query((rs, row) -> new PhoneVerification(new PhoneVerificationId(rs.getObject("id", UUID.class)),
                        new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                        new PhoneNumber(rs.getString("phone")), rs.getString("name"),
                        new TokenHash(rs.getString("code_hash")), rs.getInt("attempts"), instant(rs, "created_at"),
                        instant(rs, "expires_at"), instant(rs, "confirmed_at")))
                .optional();
    }

    @Override
    public long countSince(EstablishmentId establishmentId, PhoneNumber phone, Instant since) {
        return jdbc.sql("""
                        SELECT count(*) FROM phone_verification
                         WHERE establishment_id = :establishmentId AND phone = :phone AND created_at > :since
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .param("since", utc(since))
                .query(Long.class)
                .single();
    }

    @Override
    public boolean saveIfUnconfirmed(PhoneVerification v) {
        return jdbc.sql("""
                        UPDATE phone_verification SET attempts = :attempts, confirmed_at = :confirmedAt
                         WHERE id = :id AND establishment_id = :establishmentId AND confirmed_at IS NULL
                        """)
                .param("attempts", v.attempts())
                .param("confirmedAt", utc(v.confirmedAt()))
                .param("id", v.id().value())
                .param("establishmentId", v.establishmentId().value())
                .update() == 1;
    }

    // --- Datas: no banco, timestamptz; no domínio, Instant.

    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
