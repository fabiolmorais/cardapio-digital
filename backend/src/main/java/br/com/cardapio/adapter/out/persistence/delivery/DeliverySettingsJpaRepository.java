package br.com.cardapio.adapter.out.persistence.delivery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface DeliverySettingsJpaRepository extends JpaRepository<DeliverySettingsJpaEntity, UUID> {

    Optional<DeliverySettingsJpaEntity> findByEstablishmentId(UUID establishmentId);
}
