package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "delivery_hours")
class DeliveryHoursJpaEntity extends EstablishmentScopedEntity {

    @Id
    private UUID id;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(nullable = false)
    private LocalTime opens;

    @Column(nullable = false)
    private LocalTime closes;

    protected DeliveryHoursJpaEntity() {
    }

    DeliveryHoursJpaEntity(UUID id, UUID establishmentId, short dayOfWeek, LocalTime opens, LocalTime closes) {
        super(establishmentId);
        this.id = id;
        this.dayOfWeek = dayOfWeek;
        this.opens = opens;
        this.closes = closes;
    }

    short getDayOfWeek() { return dayOfWeek; }
    LocalTime getOpens() { return opens; }
    LocalTime getCloses() { return closes; }
}
