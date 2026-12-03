package br.com.cardapio.adapter.out.persistence.order;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_order")
class OrderJpaEntity extends EstablishmentScopedEntity {

    @Id
    private UUID id;

    @Column(name = "tab_id", nullable = false)
    private UUID tabId;

    @Column(name = "table_id", nullable = false)
    private UUID tableId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "placed_by")
    private UUID placedBy;

    /** O cliente do delivery (ADR 0016); null nos pedidos do salão. */
    @Column(name = "customer_id")
    private UUID customerId;

    @Column(nullable = false)
    private int number;

    @Column(nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "client_request_id")
    private UUID clientRequestId;

    @Column(name = "duplicate_confirmed", nullable = false)
    private boolean duplicateConfirmed;

    protected OrderJpaEntity() {
    }

    OrderJpaEntity(UUID id, UUID establishmentId, UUID tabId, UUID tableId, UUID sessionId, UUID placedBy,
                   UUID customerId, int number, String status, Instant createdAt, UUID approvedBy, Instant approvedAt,
                   UUID clientRequestId, boolean duplicateConfirmed) {
        super(establishmentId);
        this.id = id;
        this.tabId = tabId;
        this.tableId = tableId;
        this.sessionId = sessionId;
        this.placedBy = placedBy;
        this.customerId = customerId;
        this.clientRequestId = clientRequestId;
        this.duplicateConfirmed = duplicateConfirmed;
        this.number = number;
        this.status = status;
        this.createdAt = createdAt;
        this.approvedBy = approvedBy;
        this.approvedAt = approvedAt;
    }

    UUID getId() { return id; }
    UUID getTabId() { return tabId; }
    UUID getTableId() { return tableId; }
    UUID getSessionId() { return sessionId; }
    UUID getPlacedBy() { return placedBy; }
    UUID getCustomerId() { return customerId; }
    UUID getClientRequestId() { return clientRequestId; }
    boolean isDuplicateConfirmed() { return duplicateConfirmed; }
    int getNumber() { return number; }
    String getStatus() { return status; }
    Instant getCreatedAt() { return createdAt; }
    UUID getApprovedBy() { return approvedBy; }
    Instant getApprovedAt() { return approvedAt; }
}
