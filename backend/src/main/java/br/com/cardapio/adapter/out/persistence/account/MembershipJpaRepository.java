package br.com.cardapio.adapter.out.persistence.account;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface MembershipJpaRepository extends JpaRepository<MembershipJpaEntity, UUID> {

    String ACTIVE_MEMBERSHIP = """
            SELECT  m.id as membershipId,
                    e.id as establishmentId,
                    e.name as establishmentName,
                    e.slug as establishmentSlug,
                    e.timeZone as establishmentTimeZone,
                    m.role as role
            FROM MembershipJpaEntity m, EstablishmentJpaEntity e
            WHERE e.id = m.establishmentId
                AND m.active = true
                AND e.active = true
                AND m.userId = :userId
            """;

    /**
     * A unidade usada por último primeiro (a sessão mais nova da pessoa em cada uma; o login entra
     * nela), depois por nome.
     */
    @Query(ACTIVE_MEMBERSHIP + """
             order by (SELECT max(r.createdAt) FROM RefreshTokenJpaEntity r
                        WHERE r.userId = m.userId AND r.establishmentId = e.id) desc nulls last, e.name, e.id
            """)
    List<ActiveMembershipRow> findActiveByUser(@Param("userId") UUID userId);

    @Query(ACTIVE_MEMBERSHIP + " and e.id = :establishmentId")
    Optional<ActiveMembershipRow> findActive(@Param("userId") UUID userId, @Param("establishmentId") UUID establishmentId);

    String TEAM_MEMBER_WITH_ACCESS = """
            SELECT  m.id as id,
                    m.userId as userId,
                    m.establishmentId as establishmentId,
                    m.role as role,
                    m.pinHash as pinHash,
                    m.active as active,
                    u.name as name,
                    (SELECT max(r.createdAt) FROM RefreshTokenJpaEntity r
                      WHERE r.userId = m.userId AND r.establishmentId = m.establishmentId) as lastAccessAt
            FROM MembershipJpaEntity m
            JOIN UserJpaEntity u ON u.id = m.userId
            WHERE m.establishmentId = :establishmentId
            """;

    /** Vínculo + nome da pessoa numa consulta só (sem N+1). */
    String TEAM_MEMBER = """
            SELECT  m.id as id,
                    m.userId as userId,
                    m.establishmentId as establishmentId,
                    m.role as role,
                    m.pinHash as pinHash,
                    m.active as active,
                    u.name as name
            FROM MembershipJpaEntity m
            JOIN UserJpaEntity u ON u.id = m.userId
            WHERE m.establishmentId = :establishmentId
            """;

    /**
     * Ativos primeiro, depois por nome; o id desempata para a paginação ficar estável. O último
     * acesso é a sessão mais nova (login ou renovação) da pessoa neste restaurante.
     */
    @Query(value = TEAM_MEMBER_WITH_ACCESS + " ORDER BY m.active DESC, lower(u.name), m.id",
            countQuery = "SELECT count(m) FROM MembershipJpaEntity m WHERE m.establishmentId = :establishmentId")
    Page<TeamMemberAccessRow> findTeam(@Param("establishmentId") UUID establishmentId, Pageable pageable);

    /**
     * Quem pode entrar por PIN: ativos e que não são o dono. No celular do entregador, só os
     * entregadores; nos outros aparelhos, todos menos eles.
     */
    @Query(value = TEAM_MEMBER + """
             AND m.active = true AND m.role <> 'OWNER'
             AND ((:couriers = true AND m.role = 'COURIER') OR (:couriers = false AND m.role <> 'COURIER'))
            ORDER BY lower(u.name), m.id""",
            countQuery = """
                    SELECT count(m) FROM MembershipJpaEntity m
                     WHERE m.establishmentId = :establishmentId AND m.active = true AND m.role <> 'OWNER'
                       AND ((:couriers = true AND m.role = 'COURIER') OR (:couriers = false AND m.role <> 'COURIER'))
                    """)
    Page<TeamMemberRow> findPinMembers(@Param("establishmentId") UUID establishmentId,
                                       @Param("couriers") boolean couriers, Pageable pageable);

    /**
     * SELECT … FOR UPDATE: trava a linha do vínculo até o fim da transação. Outra transação que
     * pedir a mesma trava espera aqui. Usado para contar as tentativas de PIN sem perder nenhuma.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MembershipJpaEntity m WHERE m.id = :id AND m.establishmentId = :establishmentId")
    Optional<MembershipJpaEntity> lockById(@Param("id") UUID id, @Param("establishmentId") UUID establishmentId);

    @Query(TEAM_MEMBER + " AND m.id = :id")
    Optional<TeamMemberRow> findTeamMember(@Param("establishmentId") UUID establishmentId, @Param("id") UUID id);
}
