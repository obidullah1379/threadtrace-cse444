package edu.cse444.threadtrace.lineage.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lot_lineage_edges")
public class LotLineageEdge {

    @Id
    private UUID id;

    @Column(name = "parent_lot_id", nullable = false, updatable = false)
    private UUID parentLotId;

    @Column(name = "child_lot_id", nullable = false, updatable = false)
    private UUID childLotId;

    @Column(name = "event_id", updatable = false)
    private UUID eventId;

    @Column(name = "allocated_quantity", nullable = false, updatable = false, precision = 14, scale = 4)
    private BigDecimal allocatedQuantity;

    @Column(name = "allocated_ratio", nullable = false, updatable = false, precision = 8, scale = 6)
    private BigDecimal allocatedRatio;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LotLineageEdge() {}

    public LotLineageEdge(UUID id, UUID parentLotId, UUID childLotId, UUID eventId,
                          BigDecimal allocatedQuantity, BigDecimal allocatedRatio) {
        this.id = id != null ? id : UUID.randomUUID();
        this.parentLotId = parentLotId;
        this.childLotId = childLotId;
        this.eventId = eventId;
        this.allocatedQuantity = allocatedQuantity;
        this.allocatedRatio = allocatedRatio != null ? allocatedRatio : BigDecimal.ONE;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getParentLotId() { return parentLotId; }
    public UUID getChildLotId() { return childLotId; }
    public UUID getEventId() { return eventId; }
    public BigDecimal getAllocatedQuantity() { return allocatedQuantity; }
    public BigDecimal getAllocatedRatio() { return allocatedRatio; }
    public Instant getCreatedAt() { return createdAt; }
}
