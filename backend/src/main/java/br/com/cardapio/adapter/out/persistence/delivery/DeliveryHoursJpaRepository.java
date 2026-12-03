package br.com.cardapio.adapter.out.persistence.delivery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

interface DeliveryHoursJpaRepository extends JpaRepository<DeliveryHoursJpaEntity, UUID> {

    List<DeliveryHoursJpaEntity> findByEstablishmentIdOrderByDayOfWeekAscOpensAsc(UUID establishmentId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM DeliveryHoursJpaEntity h WHERE h.establishmentId = :establishmentId")
    void deleteAllOf(@Param("establishmentId") UUID establishmentId);
}
