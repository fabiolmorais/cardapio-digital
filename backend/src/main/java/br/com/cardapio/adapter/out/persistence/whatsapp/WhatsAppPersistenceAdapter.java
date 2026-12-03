package br.com.cardapio.adapter.out.persistence.whatsapp;

import br.com.cardapio.application.port.out.whatsapp.CustomerLinkPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConfirmationPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConversationPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import br.com.cardapio.domain.whatsapp.model.CustomerLink;
import br.com.cardapio.domain.whatsapp.model.CustomerLinkId;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccountId;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConfirmation;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConfirmationId;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConversation;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConversationId;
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
 * O WhatsApp de cada restaurante, as conversas, os links e as confirmações, em SQL. O restaurante vai
 * em todo WHERE (a barreira entre restaurantes); a única exceção é achar o restaurante pelo número da
 * Meta, que é como o aviso do WhatsApp diz de quem é a mensagem.
 */
@Component
class WhatsAppPersistenceAdapter implements WhatsAppAccountPort, WhatsAppConversationPort, CustomerLinkPort,
        WhatsAppConfirmationPort {

    private final JdbcClient jdbc;

    WhatsAppPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // --- O número e a resposta automática

    @Override
    public Optional<WhatsAppAccount> find(EstablishmentId establishmentId) {
        return jdbc.sql("SELECT * FROM whatsapp_account WHERE establishment_id = :establishmentId")
                .param("establishmentId", establishmentId.value())
                .query(WhatsAppPersistenceAdapter::account)
                .optional();
    }

    @Override
    public Optional<WhatsAppAccount> findByPhoneNumberId(String phoneNumberId) {
        if (phoneNumberId == null || phoneNumberId.isBlank()) {
            return Optional.empty();
        }
        return jdbc.sql("SELECT * FROM whatsapp_account WHERE phone_number_id = :phoneNumberId")
                .param("phoneNumberId", phoneNumberId)
                .query(WhatsAppPersistenceAdapter::account)
                .optional();
    }

    @Override
    public void save(WhatsAppAccount a) {
        jdbc.sql("""
                        INSERT INTO whatsapp_account (id, establishment_id, phone_number_id, display_phone, connected_at,
                                                      auto_reply, reply_text, updated_at)
                        VALUES (:id, :establishmentId, :phoneNumberId, :displayPhone, :connectedAt, :autoReply,
                                :replyText, :updatedAt)
                        ON CONFLICT (establishment_id) DO UPDATE SET
                            phone_number_id = EXCLUDED.phone_number_id, display_phone = EXCLUDED.display_phone,
                            connected_at = EXCLUDED.connected_at, auto_reply = EXCLUDED.auto_reply,
                            reply_text = EXCLUDED.reply_text, updated_at = EXCLUDED.updated_at
                        """)
                .param("id", a.id().value())
                .param("establishmentId", a.establishmentId().value())
                .param("phoneNumberId", a.phoneNumberId())
                .param("displayPhone", a.displayPhone() == null ? null : a.displayPhone().value())
                .param("connectedAt", utc(a.connectedAt()))
                .param("autoReply", a.autoReply())
                .param("replyText", a.replyText())
                .param("updatedAt", utc(a.updatedAt()))
                .update();
    }

    private static WhatsAppAccount account(ResultSet rs, int row) throws SQLException {
        String displayPhone = rs.getString("display_phone");
        return new WhatsAppAccount(new WhatsAppAccountId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)), rs.getString("phone_number_id"),
                displayPhone == null ? null : new PhoneNumber(displayPhone), instant(rs, "connected_at"),
                rs.getBoolean("auto_reply"), rs.getString("reply_text"), instant(rs, "updated_at"));
    }

    // --- Conversas

    @Override
    public Optional<WhatsAppConversation> find(EstablishmentId establishmentId, PhoneNumber phone) {
        return jdbc.sql("""
                        SELECT * FROM whatsapp_conversation
                         WHERE establishment_id = :establishmentId AND phone = :phone
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .query((rs, row) -> new WhatsAppConversation(
                        new WhatsAppConversationId(rs.getObject("id", UUID.class)),
                        new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                        new PhoneNumber(rs.getString("phone")), instant(rs, "last_inbound_at"),
                        instant(rs, "last_auto_reply_at"), instant(rs, "last_staff_reply_at")))
                .optional();
    }

    @Override
    public void save(WhatsAppConversation c) {
        // Duas mensagens ao mesmo tempo: a segunda atualiza a linha da primeira, guardando o mais recente.
        jdbc.sql("""
                        INSERT INTO whatsapp_conversation (id, establishment_id, phone, last_inbound_at,
                                                           last_auto_reply_at, last_staff_reply_at)
                        VALUES (:id, :establishmentId, :phone, :lastInboundAt, :lastAutoReplyAt, :lastStaffReplyAt)
                        ON CONFLICT (establishment_id, phone) DO UPDATE SET
                            last_inbound_at = GREATEST(whatsapp_conversation.last_inbound_at,
                                                       EXCLUDED.last_inbound_at),
                            last_auto_reply_at = GREATEST(whatsapp_conversation.last_auto_reply_at,
                                                          EXCLUDED.last_auto_reply_at),
                            last_staff_reply_at = GREATEST(whatsapp_conversation.last_staff_reply_at,
                                                           EXCLUDED.last_staff_reply_at)
                        """)
                .param("id", c.id().value())
                .param("establishmentId", c.establishmentId().value())
                .param("phone", c.phone().value())
                .param("lastInboundAt", utc(c.lastInboundAt()))
                .param("lastAutoReplyAt", utc(c.lastAutoReplyAt()))
                .param("lastStaffReplyAt", utc(c.lastStaffReplyAt()))
                .update();
    }

    // --- Links da resposta automática

    @Override
    public void insert(CustomerLink l) {
        jdbc.sql("""
                        INSERT INTO customer_link (id, establishment_id, phone, name, token_hash, created_at,
                                                   expires_at, used_at)
                        VALUES (:id, :establishmentId, :phone, :name, :tokenHash, :createdAt, :expiresAt, :usedAt)
                        """)
                .param("id", l.id().value())
                .param("establishmentId", l.establishmentId().value())
                .param("phone", l.phone().value())
                .param("name", l.name())
                .param("tokenHash", l.tokenHash().value())
                .param("createdAt", utc(l.createdAt()))
                .param("expiresAt", utc(l.expiresAt()))
                .param("usedAt", utc(l.usedAt()))
                .update();
    }

    @Override
    public Optional<CustomerLink> findByToken(EstablishmentId establishmentId, TokenHash tokenHash) {
        return jdbc.sql("""
                        SELECT * FROM customer_link
                         WHERE establishment_id = :establishmentId AND token_hash = :tokenHash
                        """)
                .param("establishmentId", establishmentId.value())
                .param("tokenHash", tokenHash.value())
                .query((rs, row) -> new CustomerLink(new CustomerLinkId(rs.getObject("id", UUID.class)),
                        new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                        new PhoneNumber(rs.getString("phone")), rs.getString("name"),
                        new TokenHash(rs.getString("token_hash")), instant(rs, "created_at"),
                        instant(rs, "expires_at"), instant(rs, "used_at")))
                .optional();
    }

    @Override
    public boolean markUsed(CustomerLink used) {
        return jdbc.sql("""
                        UPDATE customer_link SET used_at = :usedAt
                         WHERE establishment_id = :establishmentId AND id = :id AND used_at IS NULL
                        """)
                .param("usedAt", utc(used.usedAt()))
                .param("establishmentId", used.establishmentId().value())
                .param("id", used.id().value())
                .update() == 1;
    }

    // --- Confirmações pela mensagem

    @Override
    public void insert(WhatsAppConfirmation c) {
        jdbc.sql("""
                        INSERT INTO whatsapp_confirmation (id, establishment_id, phone, name, code_hash, poll_token_hash,
                                                           created_at, expires_at, confirmed_at, claimed_at)
                        VALUES (:id, :establishmentId, :phone, :name, :codeHash, :pollTokenHash, :createdAt,
                                :expiresAt, :confirmedAt, :claimedAt)
                        """)
                .param("id", c.id().value())
                .param("establishmentId", c.establishmentId().value())
                .param("phone", c.phone().value())
                .param("name", c.name())
                .param("codeHash", c.codeHash().value())
                .param("pollTokenHash", c.pollTokenHash().value())
                .param("createdAt", utc(c.createdAt()))
                .param("expiresAt", utc(c.expiresAt()))
                .param("confirmedAt", utc(c.confirmedAt()))
                .param("claimedAt", utc(c.claimedAt()))
                .update();
    }

    @Override
    public long countSince(EstablishmentId establishmentId, PhoneNumber phone, Instant since) {
        return jdbc.sql("""
                        SELECT count(*) FROM whatsapp_confirmation
                         WHERE establishment_id = :establishmentId AND phone = :phone AND created_at >= :since
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .param("since", utc(since))
                .query(Long.class)
                .single();
    }

    @Override
    public List<WhatsAppConfirmation> findOpen(EstablishmentId establishmentId, PhoneNumber phone, Instant now) {
        return jdbc.sql("""
                        SELECT * FROM whatsapp_confirmation
                         WHERE establishment_id = :establishmentId AND phone = :phone
                           AND confirmed_at IS NULL AND expires_at > :now
                         ORDER BY created_at DESC, id
                         LIMIT :max
                        """)
                .param("establishmentId", establishmentId.value())
                .param("phone", phone.value())
                .param("now", utc(now))
                .param("max", WhatsAppConfirmation.MAX_PER_WINDOW)
                .query(WhatsAppPersistenceAdapter::confirmation)
                .list();
    }

    @Override
    public Optional<WhatsAppConfirmation> findByPollToken(EstablishmentId establishmentId, TokenHash pollTokenHash) {
        return jdbc.sql("""
                        SELECT * FROM whatsapp_confirmation
                         WHERE establishment_id = :establishmentId AND poll_token_hash = :pollTokenHash
                        """)
                .param("establishmentId", establishmentId.value())
                .param("pollTokenHash", pollTokenHash.value())
                .query(WhatsAppPersistenceAdapter::confirmation)
                .optional();
    }

    @Override
    public boolean markConfirmed(WhatsAppConfirmation confirmed) {
        return jdbc.sql("""
                        UPDATE whatsapp_confirmation SET confirmed_at = :confirmedAt
                         WHERE establishment_id = :establishmentId AND id = :id AND confirmed_at IS NULL
                        """)
                .param("confirmedAt", utc(confirmed.confirmedAt()))
                .param("establishmentId", confirmed.establishmentId().value())
                .param("id", confirmed.id().value())
                .update() == 1;
    }

    @Override
    public boolean markClaimed(WhatsAppConfirmation claimed) {
        return jdbc.sql("""
                        UPDATE whatsapp_confirmation SET claimed_at = :claimedAt
                         WHERE establishment_id = :establishmentId AND id = :id
                           AND confirmed_at IS NOT NULL AND claimed_at IS NULL
                        """)
                .param("claimedAt", utc(claimed.claimedAt()))
                .param("establishmentId", claimed.establishmentId().value())
                .param("id", claimed.id().value())
                .update() == 1;
    }

    private static WhatsAppConfirmation confirmation(ResultSet rs, int row) throws SQLException {
        return new WhatsAppConfirmation(new WhatsAppConfirmationId(rs.getObject("id", UUID.class)),
                new EstablishmentId(rs.getObject("establishment_id", UUID.class)),
                new PhoneNumber(rs.getString("phone")), rs.getString("name"),
                new TokenHash(rs.getString("code_hash")), new TokenHash(rs.getString("poll_token_hash")),
                instant(rs, "created_at"), instant(rs, "expires_at"), instant(rs, "confirmed_at"),
                instant(rs, "claimed_at"));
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
