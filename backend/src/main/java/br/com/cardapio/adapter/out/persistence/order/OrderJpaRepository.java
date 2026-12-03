package br.com.cardapio.adapter.out.persistence.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface OrderJpaRepository extends JpaRepository<OrderJpaEntity, UUID> {

    Optional<OrderJpaEntity> findByIdAndEstablishmentId(UUID id, UUID establishmentId);

    List<OrderJpaEntity> findByEstablishmentIdAndTabIdOrderByCreatedAtAscNumberAsc(UUID establishmentId, UUID tabId);

    long countByEstablishmentIdAndSessionIdAndCreatedAtAfter(UUID establishmentId, UUID sessionId, Instant instant);

    Optional<OrderJpaEntity> findByEstablishmentIdAndClientRequestId(UUID establishmentId, UUID clientRequestId);

    /** O nome de quem é da equipe deste restaurante (a pessoa desligada continua aqui: a história fica). */
    @Query("""
            SELECT u.id AS id, u.name AS name
              FROM UserJpaEntity u
              JOIN MembershipJpaEntity m ON m.userId = u.id
             WHERE m.establishmentId = :establishmentId AND u.id IN :ids
            """)
    List<StaffNameRow> findStaffNames(@Param("establishmentId") UUID establishmentId,
                                      @Param("ids") Collection<UUID> ids);

    /**
     * O próximo número do dia, numa instrução só: cria a linha do dia com 1, ou soma 1 à que existe.
     * O dia é calculado NO BANCO, no fuso do restaurante (establishment.time_zone). O ON CONFLICT
     * trava a linha do dia: dois pedidos juntos recebem números diferentes.
     */
    @Query(nativeQuery = true, value = """
            INSERT INTO order_counter (establishment_id, day, last_number)
            SELECT e.id, (CAST(:now AS TIMESTAMPTZ) AT TIME ZONE e.time_zone)::date, 1
              FROM establishment e
             WHERE e.id = :establishmentId
            ON CONFLICT (establishment_id, day) DO UPDATE SET last_number = order_counter.last_number + 1
            RETURNING last_number
            """)
    int nextNumber(@Param("establishmentId") UUID establishmentId, @Param("now") Instant now);

    /** Grava a resposta do garçom só se o pedido ainda estiver no status esperado: 1 linha ou 0. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OrderJpaEntity o
               SET o.status = :status, o.approvedBy = :approvedBy, o.approvedAt = :approvedAt
             WHERE o.id = :id AND o.establishmentId = :establishmentId AND o.status = :expected
            """)
    int updateIfStatus(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId,
                       @Param("expected") String expected, @Param("status") String status,
                       @Param("approvedBy") UUID approvedBy, @Param("approvedAt") Instant approvedAt);

    /** Os pedidos parados na confirmação, com a mesa e o setor, do mais antigo ao mais novo. */
    @Query(value = """
            SELECT new br.com.cardapio.adapter.out.persistence.order.WaitingOrderRow(o, t.label, s.name)
              FROM OrderJpaEntity o
              JOIN DiningTableJpaEntity t ON t.id = o.tableId
              JOIN SectorJpaEntity s ON s.id = t.sectorId
             WHERE o.establishmentId = :establishmentId AND o.status = 'PENDING_APPROVAL'
               AND o.customerId IS NULL
             ORDER BY o.createdAt, o.number
            """,
            countQuery = """
            SELECT count(o) FROM OrderJpaEntity o
             WHERE o.establishmentId = :establishmentId AND o.status = 'PENDING_APPROVAL'
               AND o.customerId IS NULL
            """)
    Page<WaitingOrderRow> findWaitingApproval(@Param("establishmentId") UUID establishmentId, Pageable pageable);

    /** A comanda mudou de mesa ou se juntou a outra (ADR 0012): os pedidos vão junto. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE customer_order SET tab_id = :toTab, table_id = :toTable
             WHERE tab_id = :fromTab AND establishment_id = :establishmentId
            """)
    int moveToTab(@Param("establishmentId") UUID establishmentId, @Param("fromTab") UUID fromTab,
                  @Param("toTab") UUID toTab, @Param("toTable") UUID toTable);
}
