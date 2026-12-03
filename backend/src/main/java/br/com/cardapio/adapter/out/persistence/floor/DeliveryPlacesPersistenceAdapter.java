package br.com.cardapio.adapter.out.persistence.floor;

import br.com.cardapio.application.port.out.delivery.DeliveryPlacesPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.floor.model.DiningTable;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.floor.model.SectorId;
import br.com.cardapio.domain.floor.model.TableKind;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Os lugares do delivery, em SQL: o "ON CONFLICT DO NOTHING" nos índices únicos (um setor Delivery
 * e um lugar de cada tipo por restaurante) resolve duas gravações ao mesmo tempo. Nativa: o
 * restaurante vai em todo WHERE.
 */
@Component
class DeliveryPlacesPersistenceAdapter implements DeliveryPlacesPort {

    private final JdbcClient jdbc;

    DeliveryPlacesPersistenceAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SectorId ensureSector(EstablishmentId establishmentId, SectorId candidate, String name) {
        jdbc.sql("""
                        INSERT INTO sector (id, establishment_id, name, position, active, kind)
                        VALUES (:id, :establishmentId, :name, 0, TRUE, 'DELIVERY')
                        ON CONFLICT (establishment_id) WHERE kind = 'DELIVERY' DO NOTHING
                        """)
                .param("id", candidate.value())
                .param("establishmentId", establishmentId.value())
                .param("name", name)
                .update();
        return new SectorId(jdbc.sql("""
                        SELECT id FROM sector WHERE establishment_id = :establishmentId AND kind = 'DELIVERY'
                        """)
                .param("establishmentId", establishmentId.value())
                .query(UUID.class)
                .single());
    }

    @Override
    public DiningTableId ensurePlace(DiningTable place) {
        jdbc.sql("""
                        INSERT INTO dining_table (id, establishment_id, sector_id, label, public_token, token_issued_at,
                                                  active, kind)
                        VALUES (:id, :establishmentId, :sectorId, :label, :token, :issuedAt, TRUE, :kind)
                        ON CONFLICT (establishment_id, kind) WHERE kind IN ('DELIVERY', 'PICKUP') DO NOTHING
                        """)
                .param("id", place.id().value())
                .param("establishmentId", place.establishmentId().value())
                .param("sectorId", place.sectorId().value())
                .param("label", place.label())
                .param("token", place.token().value())
                .param("issuedAt", OffsetDateTime.ofInstant(place.tokenIssuedAt(), ZoneOffset.UTC))
                .param("kind", place.kind().name())
                .update();
        return find(place.establishmentId(), place.kind()).orElseThrow();
    }

    @Override
    public Optional<DiningTableId> find(EstablishmentId establishmentId, TableKind kind) {
        return jdbc.sql("SELECT id FROM dining_table WHERE establishment_id = :establishmentId AND kind = :kind")
                .param("establishmentId", establishmentId.value())
                .param("kind", kind.name())
                .query(UUID.class)
                .optional()
                .map(DiningTableId::new);
    }
}
