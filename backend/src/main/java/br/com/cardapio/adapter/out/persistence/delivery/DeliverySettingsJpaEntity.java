package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_settings")
class DeliverySettingsJpaEntity extends EstablishmentScopedEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private boolean paused;

    @Column(name = "pickup_address", length = 200)
    private String pickupAddress;

    @Column(name = "prep_minutes", nullable = false)
    private int prepMinutes;

    @Column(name = "pay_pix", nullable = false)
    private boolean payPix;

    @Column(name = "pay_card", nullable = false)
    private boolean payCard;

    @Column(name = "pay_cash", nullable = false)
    private boolean payCash;

    @Column(name = "auto_accept", nullable = false)
    private boolean autoAccept;

    @Column(name = "pay_on_pickup_known_only", nullable = false)
    private boolean payOnPickupKnownOnly;

    @Column(name = "courier_assembles", nullable = false)
    private boolean courierAssembles;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeliverySettingsJpaEntity() {
    }

    DeliverySettingsJpaEntity(UUID id, UUID establishmentId, boolean enabled, boolean paused, String pickupAddress,
                              int prepMinutes, boolean payPix, boolean payCard, boolean payCash, boolean autoAccept,
                              boolean payOnPickupKnownOnly, boolean courierAssembles, Instant updatedAt) {
        super(establishmentId);
        this.id = id;
        this.enabled = enabled;
        this.paused = paused;
        this.pickupAddress = pickupAddress;
        this.prepMinutes = prepMinutes;
        this.payPix = payPix;
        this.payCard = payCard;
        this.payCash = payCash;
        this.autoAccept = autoAccept;
        this.payOnPickupKnownOnly = payOnPickupKnownOnly;
        this.courierAssembles = courierAssembles;
        this.updatedAt = updatedAt;
    }

    UUID getId() { return id; }
    boolean isEnabled() { return enabled; }
    boolean isPaused() { return paused; }
    String getPickupAddress() { return pickupAddress; }
    int getPrepMinutes() { return prepMinutes; }
    boolean isPayPix() { return payPix; }
    boolean isPayCard() { return payCard; }
    boolean isPayCash() { return payCash; }
    boolean isAutoAccept() { return autoAccept; }
    boolean isPayOnPickupKnownOnly() { return payOnPickupKnownOnly; }
    boolean isCourierAssembles() { return courierAssembles; }
    Instant getUpdatedAt() { return updatedAt; }
}
