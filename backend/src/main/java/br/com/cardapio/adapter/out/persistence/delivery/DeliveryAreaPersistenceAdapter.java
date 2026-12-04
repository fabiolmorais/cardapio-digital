package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.delivery.model.DeliveryAreaId;
import br.com.cardapio.domain.delivery.model.DeliveryFeeBand;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A área de entrega e as faixas de taxa, em SQL. Nativa: o restaurante vai em todo WHERE (é a barreira
 * entre restaurantes, já que o filtro do Hibernate não vale aqui).
 */
@Component
class DeliveryAreaPersistenceAdapter implements DeliveryAreaPort {

    private final JdbcClient jdbc;

    DeliveryAreaPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<DeliveryArea> find(EstablishmentId establishmentId) {
        List<DeliveryFeeBand> bands = jdbc.sql("""
                        SELECT up_to_meters, fee_cents FROM delivery_fee_band
                         WHERE establishment_id = :establishmentId
                         ORDER BY up_to_meters
                        """)
                .param("establishmentId", establishmentId.value())
                .query((rs, row) -> new DeliveryFeeBand(rs.getInt("up_to_meters"),
                        Money.ofCents(rs.getLong("fee_cents"))))
                .list();
        return jdbc.sql("""
                        SELECT * FROM delivery_area WHERE establishment_id = :establishmentId
                        """)
                .param("establishmentId", establishmentId.value())
                .query((rs, row) -> {
                    double latitude = rs.getDouble("origin_latitude");
                    GeoPoint origin = rs.wasNull() ? null : new GeoPoint(latitude, rs.getDouble("origin_longitude"));
                    EnumSet<PaymentMethod> payments = EnumSet.noneOf(PaymentMethod.class);
                    if (rs.getBoolean("pay_pix")) {
                        payments.add(PaymentMethod.PIX);
                    }
                    if (rs.getBoolean("pay_card")) {
                        payments.add(PaymentMethod.CARD);
                    }
                    if (rs.getBoolean("pay_cash")) {
                        payments.add(PaymentMethod.CASH);
                    }
                    return new DeliveryArea(new DeliveryAreaId(rs.getObject("id", UUID.class)), establishmentId,
                            rs.getBoolean("delivers"), origin, bands, Money.ofCents(rs.getLong("minimum_order_cents")),
                            payments, rs.getObject("updated_at", OffsetDateTime.class).toInstant());
                })
                .optional();
    }

    @Override
    public void save(DeliveryArea area) {
        UUID establishmentId = area.establishmentId().value();
        jdbc.sql("""
                        INSERT INTO delivery_area (id, establishment_id, delivers, origin_latitude, origin_longitude,
                                                   minimum_order_cents, pay_pix, pay_card, pay_cash, updated_at)
                        VALUES (:id, :establishmentId, :delivers, :latitude, :longitude, :minimumOrder, :pix, :card,
                                :cash, :updatedAt)
                        ON CONFLICT (establishment_id) DO UPDATE
                           SET delivers = EXCLUDED.delivers, origin_latitude = EXCLUDED.origin_latitude,
                               origin_longitude = EXCLUDED.origin_longitude,
                               minimum_order_cents = EXCLUDED.minimum_order_cents, pay_pix = EXCLUDED.pay_pix,
                               pay_card = EXCLUDED.pay_card, pay_cash = EXCLUDED.pay_cash,
                               updated_at = EXCLUDED.updated_at
                        """)
                .param("id", area.id().value())
                .param("establishmentId", establishmentId)
                .param("delivers", area.delivers())
                .param("latitude", area.origin() == null ? null : area.origin().latitude())
                .param("longitude", area.origin() == null ? null : area.origin().longitude())
                .param("minimumOrder", area.minimumOrder().cents())
                .param("pix", area.payOnDelivery().contains(PaymentMethod.PIX))
                .param("card", area.payOnDelivery().contains(PaymentMethod.CARD))
                .param("cash", area.payOnDelivery().contains(PaymentMethod.CASH))
                .param("updatedAt", OffsetDateTime.ofInstant(area.updatedAt(), ZoneOffset.UTC))
                .update();
        // As faixas são trocadas inteiras: a tela manda todas de uma vez.
        jdbc.sql("DELETE FROM delivery_fee_band WHERE establishment_id = :establishmentId")
                .param("establishmentId", establishmentId)
                .update();
        for (DeliveryFeeBand band : area.bands()) {
            jdbc.sql("""
                            INSERT INTO delivery_fee_band (id, establishment_id, up_to_meters, fee_cents)
                            VALUES (:id, :establishmentId, :upToMeters, :feeCents)
                            """)
                    .param("id", UUID.randomUUID())
                    .param("establishmentId", establishmentId)
                    .param("upToMeters", band.upToMeters())
                    .param("feeCents", band.fee().cents())
                    .update();
        }
    }
}
