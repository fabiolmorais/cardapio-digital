package br.com.cardapio.adapter.out.persistence.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

interface TabJpaRepository extends JpaRepository<TabJpaEntity, UUID> {

    @Query("""
            SELECT t FROM TabJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.tableId = :tableId AND t.status IN ('OPEN', 'CLOSING')
               AND t.channel = 'TABLE'
            """)
    Optional<TabJpaEntity> findOpen(@Param("establishmentId") UUID establishmentId, @Param("tableId") UUID tableId);

    /** Trava a linha da comanda aberta até o fim da transação; vazio se ela já foi fechada. */
    @Query(nativeQuery = true, value = """
            SELECT id FROM tab
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
               FOR UPDATE
            """)
    Optional<UUID> lockOpen(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId);

    /** Abre a comanda, a menos que o índice "uma aberta por mesa" já tenha uma (aí não grava: 0 linhas). */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO tab (id, establishment_id, table_id, status, opened_at)
            VALUES (:id, :establishmentId, :tableId, 'OPEN', :openedAt)
            ON CONFLICT (table_id) WHERE status IN ('OPEN', 'CLOSING') AND channel = 'TABLE' DO NOTHING
            """)
    int insertIfNoneOpen(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
                         @Param("tableId") UUID tableId, @Param("openedAt") Instant openedAt);

    @Query("""
            SELECT new br.com.cardapio.adapter.out.persistence.order.TabRow(t, d.label, s.name)
              FROM TabJpaEntity t
              JOIN DiningTableJpaEntity d ON d.id = t.tableId
              JOIN SectorJpaEntity s ON s.id = d.sectorId
             WHERE t.id = :id AND t.establishmentId = :establishmentId
            """)
    Optional<TabRow> findView(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId);

    /**
     * Fecha só se ainda estiver aberta: 1 linha ou 0. Grava também a taxa de serviço (RF39): a
     * oferecida, a cobrada e para quem ficou.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE tab
               SET status = 'CLOSED', closed_at = :closedAt, closed_by = :closedBy,
                   total_cents = :totalCents, payment_method = :paymentMethod,
                   service_percent = :servicePercent, service_accepted = :serviceAccepted,
                   service_custom_cents = :serviceCustom, service_cents = :serviceCents, service_destination = :serviceDestination,
                   service_waiter_id = :serviceWaiter
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
            """)
    int close(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
              @Param("closedAt") Instant closedAt, @Param("closedBy") UUID closedBy,
              @Param("totalCents") long totalCents, @Param("paymentMethod") String paymentMethod,
              @Param("servicePercent") Integer servicePercent, @Param("serviceAccepted") Boolean serviceAccepted,
              @Param("serviceCustom") Long serviceCustom, @Param("serviceCents") Long serviceCents, @Param("serviceDestination") String serviceDestination,
              @Param("serviceWaiter") UUID serviceWaiter);

    /** A taxa de serviço escolhida para a comanda aberta (a mesa ao pedir a conta, ou o garçom). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE tab SET service_percent = :percent, service_accepted = :accepted, service_custom_cents = :custom
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
            """)
    int saveService(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
                    @Param("percent") Integer percent, @Param("accepted") Boolean accepted,
                    @Param("custom") Long custom);

    /**
     * Quem mais atendeu a mesa nesta comanda: chamados aceitos na mesa desde a abertura e itens
     * entregues da comanda. No balcão, que não tem chamados, contam também os pedidos que a pessoa
     * lançou (ADR 0015). Empate: quem fez por último.
     */
    @Query(nativeQuery = true, value = """
            SELECT who FROM (
                SELECT c.accepted_by AS who, c.accepted_at AS at FROM call c
                 WHERE c.establishment_id = :establishmentId AND c.table_id = :tableId
                   AND c.accepted_by IS NOT NULL AND c.created_at >= :since
                UNION ALL
                SELECT i.delivered_by AS who, i.delivered_at AS at FROM order_item i
                  JOIN customer_order o ON o.id = i.order_id
                 WHERE o.establishment_id = :establishmentId AND o.tab_id = :tabId AND i.delivered_by IS NOT NULL
                UNION ALL
                SELECT o.placed_by AS who, o.created_at AS at FROM customer_order o
                  JOIN tab t ON t.id = o.tab_id
                 WHERE o.establishment_id = :establishmentId AND o.tab_id = :tabId AND t.channel = 'COUNTER'
                   AND o.placed_by IS NOT NULL
            ) served
             GROUP BY who
             ORDER BY count(*) DESC, max(at) DESC
             LIMIT 1
            """)
    Optional<UUID> findTopAttendant(@Param("establishmentId") UUID establishmentId, @Param("tabId") UUID tabId,
                                    @Param("tableId") UUID tableId, @Param("since") Instant since);

    /**
     * As comandas abertas com o resumo, numa consulta para a página: os pedidos e os itens entram
     * por LEFT JOIN (uma comanda sempre tem pedido, mas o LEFT não esconde nenhuma por engano) e o
     * banco soma por comanda (GROUP BY).
     */
    @Query(value = """
            SELECT new br.com.cardapio.adapter.out.persistence.order.OpenTabRow(t, d.label, s.name,
                       COALESCE(SUM(CASE WHEN i.status <> 'CANCELED' THEN i.unitPriceCents * i.quantity
                                         ELSE 0 END), 0)
                       + COALESCE((SELECT SUM(g.quantity * g.unitPriceCents)
                                     FROM TabRodizioJpaEntity r, TabRodizioGuestJpaEntity g
                                    WHERE r.tabId = t.id AND g.tabRodizioId = r.id), 0),
                       COALESCE(SUM(CASE WHEN i.status IN ('PENDING', 'PREPARING', 'READY') THEN 1
                                         ELSE 0 END), 0))
              FROM TabJpaEntity t
              JOIN DiningTableJpaEntity d ON d.id = t.tableId
              JOIN SectorJpaEntity s ON s.id = d.sectorId
              LEFT JOIN OrderJpaEntity o ON o.tabId = t.id
              LEFT JOIN OrderItemJpaEntity i ON i.orderId = o.id
             WHERE t.establishmentId = :establishmentId AND t.status IN ('OPEN', 'CLOSING')
               AND t.channel IN ('TABLE', 'COUNTER')
             GROUP BY t, d.label, s.name
             ORDER BY t.openedAt, t.id
            """,
            countQuery = """
            SELECT count(t) FROM TabJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.status IN ('OPEN', 'CLOSING')
               AND t.channel IN ('TABLE', 'COUNTER')
            """)
    Page<OpenTabRow> findOpenTabs(@Param("establishmentId") UUID establishmentId, Pageable pageable);

    /** As comandas abertas de um balcão (ADR 0015), com a mesma soma das comandas abertas. */
    @Query(value = """
            SELECT new br.com.cardapio.adapter.out.persistence.order.OpenTabRow(t, d.label, s.name,
                       COALESCE(SUM(CASE WHEN i.status <> 'CANCELED' THEN i.unitPriceCents * i.quantity
                                         ELSE 0 END), 0)
                       + COALESCE((SELECT SUM(g.quantity * g.unitPriceCents)
                                     FROM TabRodizioJpaEntity r, TabRodizioGuestJpaEntity g
                                    WHERE r.tabId = t.id AND g.tabRodizioId = r.id), 0),
                       COALESCE(SUM(CASE WHEN i.status IN ('PENDING', 'PREPARING', 'READY') THEN 1
                                         ELSE 0 END), 0))
              FROM TabJpaEntity t
              JOIN DiningTableJpaEntity d ON d.id = t.tableId
              JOIN SectorJpaEntity s ON s.id = d.sectorId
              LEFT JOIN OrderJpaEntity o ON o.tabId = t.id
              LEFT JOIN OrderItemJpaEntity i ON i.orderId = o.id
             WHERE t.establishmentId = :establishmentId AND t.status IN ('OPEN', 'CLOSING')
               AND t.channel = 'COUNTER' AND t.tableId = :counterId
             GROUP BY t, d.label, s.name
             ORDER BY t.openedAt, t.id
            """,
            countQuery = """
            SELECT count(t) FROM TabJpaEntity t
             WHERE t.establishmentId = :establishmentId AND t.status IN ('OPEN', 'CLOSING')
               AND t.channel = 'COUNTER' AND t.tableId = :counterId
            """)
    Page<OpenTabRow> findOpenAtCounter(@Param("establishmentId") UUID establishmentId,
                                       @Param("counterId") UUID counterId, Pageable pageable);

    /**
     * O histórico, em SQL nativo: o "dia" é o do restaurante, e o JPQL não tem o AT TIME ZONE do
     * Postgres. Por ser nativa, a consulta não passa pelo filtro do Hibernate: o establishment_id
     * no WHERE é a única barreira, e ele está lá.
     *
     * A primeira condição de closed_at é uma margem de um dia em UTC (nenhum fuso passa de 14 h):
     * com ela, o banco usa o índice tab_closed_idx para chegar perto, e a conversão de fuso só roda
     * nas linhas que sobraram.
     */
    @Query(nativeQuery = true, value = """
            SELECT t.id AS id, d.label AS tableLabel, s.name AS sectorName, t.opened_at AS openedAt,
                   t.closed_at AS closedAt, t.total_cents AS totalCents, t.payment_method AS paymentMethod,
                   u.name AS closedByName, t.customer_name AS customerName, t.card_number AS cardNumber
              FROM tab t
              JOIN establishment e ON e.id = t.establishment_id
              JOIN dining_table d ON d.id = t.table_id
              JOIN sector s ON s.id = d.sector_id
              LEFT JOIN app_user u ON u.id = t.closed_by
             WHERE t.establishment_id = :establishmentId AND t.status = 'CLOSED'
               AND t.closed_at >= CAST(:from AS DATE) - INTERVAL '1 day'
               AND t.closed_at < CAST(:to AS DATE) + INTERVAL '2 day'
               AND (t.closed_at AT TIME ZONE e.time_zone)::date BETWEEN :from AND :to
               AND (CAST(:tableId AS UUID) IS NULL OR t.table_id = :tableId)
             ORDER BY t.closed_at DESC, t.id
            """,
            countQuery = """
            SELECT count(*)
              FROM tab t
              JOIN establishment e ON e.id = t.establishment_id
             WHERE t.establishment_id = :establishmentId AND t.status = 'CLOSED'
               AND t.closed_at >= CAST(:from AS DATE) - INTERVAL '1 day'
               AND t.closed_at < CAST(:to AS DATE) + INTERVAL '2 day'
               AND (t.closed_at AT TIME ZONE e.time_zone)::date BETWEEN :from AND :to
               AND (CAST(:tableId AS UUID) IS NULL OR t.table_id = :tableId)
            """)
    Page<ClosedTabRow> findClosed(@Param("establishmentId") UUID establishmentId, @Param("from") LocalDate from,
                                  @Param("to") LocalDate to, @Param("tableId") UUID tableId, Pageable pageable);

    /** A comanda na mesa nova (e a abertura, na junção). Só se ainda estiver aberta: 1 linha ou 0. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE tab SET table_id = :tableId, opened_at = :openedAt, channel = :channel
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
            """)
    int saveMoved(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
                  @Param("tableId") UUID tableId, @Param("openedAt") Instant openedAt,
                  @Param("channel") String channel);

    /**
     * A comanda com o nome do cliente: a do balcão (com o cartão, se houver; o índice do cartão recusa
     * um cartão em uso) e a do delivery ou da retirada (ADR 0016).
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO tab (id, establishment_id, table_id, status, opened_at, channel, customer_name, card_number)
            VALUES (:id, :establishmentId, :tableId, 'OPEN', :openedAt, :channel, :name, :card)
            """)
    int insertWithGuest(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
                        @Param("tableId") UUID tableId, @Param("openedAt") Instant openedAt,
                        @Param("channel") String channel, @Param("name") String name, @Param("card") String card);

    /** O nome e o cartão de uma comanda aberta. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE tab SET customer_name = :name, card_number = :card
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
            """)
    int saveGuest(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId, @Param("name") String name,
                  @Param("card") String card);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE tab SET status = 'MERGED', merged_into_tab_id = :into
             WHERE id = :id AND establishment_id = :establishmentId AND status IN ('OPEN', 'CLOSING')
            """)
    int markMerged(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId, @Param("into") UUID into);
}
