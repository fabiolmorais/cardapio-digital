package br.com.cardapio.adapter.out.persistence.floor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DiningTableJpaRepository extends JpaRepository<DiningTableJpaEntity, UUID> {

    /**
     * Ativas primeiro; depois pelo tamanho do rótulo e só então pelo texto. Assim "2" vem antes
     * de "10" (pela ordem só de texto, "10" viria antes de "2").
     */
    String ORDER = " ORDER BY t.active DESC, length(t.label), lower(t.label), t.id";

    /** Os lugares do salão (mesas e balcões): o delivery e a retirada ficam fora de Mesas e QR Codes. */
    String ON_FLOOR = " AND t.kind IN ('TABLE', 'COUNTER')";

    @Query(value = "SELECT t FROM DiningTableJpaEntity t WHERE t.establishmentId = :establishmentId" + ON_FLOOR + ORDER,
            countQuery = "SELECT count(t) FROM DiningTableJpaEntity t WHERE t.establishmentId = :establishmentId"
                    + ON_FLOOR)
    Page<DiningTableJpaEntity> findAll(@Param("establishmentId") UUID establishmentId, Pageable pageable);

    @Query(value = """
            SELECT t FROM DiningTableJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.sectorId = :sectorId""" + ON_FLOOR + ORDER,
            countQuery = """
            SELECT count(t) FROM DiningTableJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.sectorId = :sectorId""" + ON_FLOOR)
    Page<DiningTableJpaEntity> findBySector(@Param("establishmentId") UUID establishmentId,
                                            @Param("sectorId") UUID sectorId, Pageable pageable);

    Optional<DiningTableJpaEntity> findByIdAndEstablishmentId(UUID id, UUID establishmentId);

    Optional<DiningTableJpaEntity> findByPublicTokenAndActiveTrue(String publicToken);

    /** Nome do restaurante só se ele estiver ativo: restaurante desativado não abre página de mesa. */
    @Query("SELECT e.name FROM EstablishmentJpaEntity e WHERE e.id = :id AND e.active = true")
    Optional<String> findActiveEstablishmentName(@Param("id") UUID establishmentId);

    @Query("""
            SELECT count(t) > 0 FROM DiningTableJpaEntity t
             WHERE t.establishmentId = :establishmentId
               AND lower(t.label) = lower(:label)
               AND t.id <> :exceptId
               AND t.kind IN ('TABLE', 'COUNTER')
            """)
    boolean labelExists(@Param("establishmentId") UUID establishmentId, @Param("label") String label,
                        @Param("exceptId") UUID exceptId);

    @Query("""
            SELECT count(t) FROM DiningTableJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.sectorId = :sectorId AND t.active = true
            """)
    long countActiveBySector(@Param("establishmentId") UUID establishmentId, @Param("sectorId") UUID sectorId);

    /**
     * O movimento das mesas pedidas: comanda aberta (ou em fechamento), conta pedida (chamado de
     * conta em aberto, ou a comanda em fechamento) e rodízio ativo na comanda aberta.
     */
    @Query(value = """
            SELECT t.id AS tableId,
                   EXISTS (SELECT 1 FROM tab b WHERE b.table_id = t.id AND b.status IN ('OPEN', 'CLOSING')
                              AND b.channel = 'TABLE') AS tabOpen,
                   (EXISTS (SELECT 1 FROM call c WHERE c.table_id = t.id AND c.type = 'BILL'
                                AND c.status IN ('PENDING', 'IN_PROGRESS'))
                    OR EXISTS (SELECT 1 FROM tab b WHERE b.table_id = t.id AND b.status = 'CLOSING')) AS billRequested,
                   EXISTS (SELECT 1 FROM tab b JOIN tab_rodizio r ON r.tab_id = b.id
                            WHERE b.table_id = t.id AND b.status IN ('OPEN', 'CLOSING')) AS rodizio
              FROM dining_table t
             WHERE t.establishment_id = :establishmentId AND t.id IN (:tableIds)
            """, nativeQuery = true)
    List<TableActivityRow> findActivity(@Param("establishmentId") UUID establishmentId,
                                                  @Param("tableIds") Collection<UUID> tableIds);

    /**
     * O mapa do salão ao vivo: cada mesa ativa (de setor ativo) com os celulares, a comanda aberta,
     * o total, os itens a caminho e as pessoas do rodízio. Uma consulta, com subconsultas por mesa
     * (índices em table_id, tab_id e order_id). Nativa: o restaurante vai no WHERE.
     */
    @Query(value = """
            SELECT d.id AS tableId, d.label AS label, s.id AS sectorId, s.name AS sectorName, d.kind AS kind,
                   (SELECT count(*) FROM table_session ts
                     WHERE ts.table_id = d.id AND ts.ended_at IS NULL AND ts.expires_at > :now
                       AND ts.blocked_at IS NULL) AS phones,
                   t.id AS tabId, t.opened_at AS tabOpenedAt,
                   COALESCE((SELECT sum(i.unit_price_cents * i.quantity) FROM customer_order o
                              JOIN order_item i ON i.order_id = o.id
                             WHERE o.tab_id = t.id AND i.status <> 'CANCELED'), 0)
                   + COALESCE((SELECT sum(g.quantity * g.unit_price_cents) FROM tab_rodizio r
                                JOIN tab_rodizio_guest g ON g.tab_rodizio_id = r.id
                               WHERE r.tab_id = t.id), 0) AS tabTotalCents,
                   (SELECT count(*) FROM customer_order o JOIN order_item i ON i.order_id = o.id
                     WHERE o.tab_id = t.id AND i.status IN ('PENDING', 'PREPARING', 'READY')) AS itemsOnTheWay,
                   COALESCE((SELECT sum(g.quantity) FROM tab_rodizio r
                              JOIN tab_rodizio_guest g ON g.tab_rodizio_id = r.id
                             WHERE r.tab_id = t.id), 0) AS rodizioPeople,
                   (SELECT count(*) FROM tab ct
                     WHERE ct.table_id = d.id AND ct.status IN ('OPEN', 'CLOSING') AND ct.channel = 'COUNTER') AS counterTabs,
                   COALESCE((SELECT sum(i.unit_price_cents * i.quantity) FROM tab ct
                              JOIN customer_order o ON o.tab_id = ct.id
                              JOIN order_item i ON i.order_id = o.id
                             WHERE ct.table_id = d.id AND ct.status IN ('OPEN', 'CLOSING') AND ct.channel = 'COUNTER'
                               AND i.status <> 'CANCELED'), 0) AS counterTotalCents,
                   (SELECT count(*) FROM tab ct
                      JOIN customer_order o ON o.tab_id = ct.id
                      JOIN order_item i ON i.order_id = o.id
                     WHERE ct.table_id = d.id AND ct.status IN ('OPEN', 'CLOSING') AND ct.channel = 'COUNTER'
                       AND i.status IN ('PENDING', 'PREPARING', 'READY')) AS counterItemsOnTheWay
              FROM dining_table d
              JOIN sector s ON s.id = d.sector_id
              -- A comanda da mesa (no balcão são várias, contadas acima: ADR 0015).
              LEFT JOIN tab t ON t.table_id = d.id AND t.status IN ('OPEN', 'CLOSING') AND t.channel = 'TABLE'
             WHERE d.establishment_id = :establishmentId AND d.active AND s.active
               AND d.kind IN ('TABLE', 'COUNTER')
             ORDER BY s.position, s.name, length(d.label), d.label
            """, nativeQuery = true)
    List<LiveTableRow> findLive(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now);

    /** O que as comandas fechadas no dia de hoje do restaurante (no fuso dele) somaram. */
    @Query(value = """
            SELECT COALESCE(sum(t.total_cents), 0)
              FROM tab t
              JOIN establishment e ON e.id = t.establishment_id
             WHERE t.establishment_id = :establishmentId AND t.status = 'CLOSED'
               AND t.closed_at >= CAST(:now AS TIMESTAMPTZ) - INTERVAL '2 day'
               AND (t.closed_at AT TIME ZONE e.time_zone)::date = (CAST(:now AS TIMESTAMPTZ) AT TIME ZONE e.time_zone)::date
            """, nativeQuery = true)
    long revenueOn(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now);

    /**
     * A taxa de serviço das comandas fechadas hoje (RF39), por garçom: a linha sem nome é a da
     * caixinha da equipe. Fora do faturado.
     */
    @Query(value = """
            SELECT u.name AS waiterName, sum(t.service_cents) AS cents
              FROM tab t
              JOIN establishment e ON e.id = t.establishment_id
              LEFT JOIN app_user u ON u.id = t.service_waiter_id
             WHERE t.establishment_id = :establishmentId AND t.status = 'CLOSED' AND t.service_cents > 0
               AND t.closed_at >= CAST(:now AS TIMESTAMPTZ) - INTERVAL '2 day'
               AND (t.closed_at AT TIME ZONE e.time_zone)::date = (CAST(:now AS TIMESTAMPTZ) AT TIME ZONE e.time_zone)::date
             GROUP BY u.name
             ORDER BY sum(t.service_cents) DESC
            """, nativeQuery = true)
    List<ServiceRow> serviceOn(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now);

    /** Uma linha da taxa de serviço do dia. */
    interface ServiceRow {
        String getWaiterName();

        long getCents();
    }

    /** A espera média (do chamado ao aceite), em segundos, dos chamados aceitos hoje no dia do restaurante. */
    @Query(value = """
            SELECT CAST(avg(EXTRACT(EPOCH FROM (c.accepted_at - c.created_at))) AS BIGINT)
              FROM call c
              JOIN establishment e ON e.id = c.establishment_id
             WHERE c.establishment_id = :establishmentId AND c.accepted_at IS NOT NULL
               AND c.created_at >= CAST(:now AS TIMESTAMPTZ) - INTERVAL '2 day'
               AND (c.created_at AT TIME ZONE e.time_zone)::date = (CAST(:now AS TIMESTAMPTZ) AT TIME ZONE e.time_zone)::date
            """, nativeQuery = true)
    Long averageWaitSeconds(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now);
}
