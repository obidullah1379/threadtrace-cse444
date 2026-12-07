package edu.cse444.threadtrace.lineage.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Immutable append-only lot event with per-lot SHA-256 hash chain (FR2, FR10).
 * No setters are provided; corrections are persisted as new CORRECTION events.
 */
@Entity
@Table(name = "lot_events")
public class LotEvent {

    @Id
    private UUID id;

    @Column(name = "lot_id", nullable = false, updatable = false)
    private UUID lotId;

    @Column(name = "sequence_no", nullable = false, updatable = false)
    private long sequenceNo;

    @Column(name = "event_type", nullable = false, updatable = false, length = 32)
    private String eventType;

    @Column(nullable = false, updatable = false, precision = 14, scale = 4)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private LotUnit unit;

    @Column(name = "input_quantity", updatable = false, precision = 14, scale = 4)
    private BigDecimal inputQuantity;

    @Column(name = "loss_percent", updatable = false, precision = 6, scale = 2)
    private BigDecimal lossPercent;

    @Column(name = "facility_id", updatable = false)
    private UUID facilityId;

    @Column(name = "production_line_id", updatable = false)
    private UUID productionLineId;

    @Column(name = "recorded_by", nullable = false, updatable = false, length = 120)
    private String recordedBy;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "metadata_json", updatable = false, columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "previous_hash", nullable = false, updatable = false, length = 64)
    private String previousHash;

    @Column(name = "event_hash", nullable = false, updatable = false, length = 64)
    private String eventHash;

    @Column(name = "correction_of_event_id", updatable = false)
    private UUID correctionOfEventId;

    @Column(nullable = false, updatable = false)
    private boolean flagged;

    @Column(name = "flag_reason", updatable = false, length = 500)
    private String flagReason;

    protected LotEvent() {}

    public LotEvent(UUID id, UUID lotId, long sequenceNo, String eventType, BigDecimal quantity, LotUnit unit,
                    BigDecimal inputQuantity, BigDecimal lossPercent, UUID facilityId, UUID productionLineId,
                    String recordedBy, Instant occurredAt, String metadataJson, String previousHash, String eventHash,
                    UUID correctionOfEventId, boolean flagged, String flagReason) {
        this.id = id != null ? id : UUID.randomUUID();
        this.lotId = lotId;
        this.sequenceNo = sequenceNo;
        this.eventType = eventType;
        this.quantity = quantity;
        this.unit = unit;
        this.inputQuantity = inputQuantity;
        this.lossPercent = lossPercent;
        this.facilityId = facilityId;
        this.productionLineId = productionLineId;
        this.recordedBy = recordedBy;
        this.occurredAt = occurredAt != null ? occurredAt : Instant.now();
        this.metadataJson = metadataJson;
        this.previousHash = previousHash;
        this.eventHash = eventHash;
        this.correctionOfEventId = correctionOfEventId;
        this.flagged = flagged;
        this.flagReason = flagReason;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        if (this.occurredAt == null) this.occurredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getLotId() { return lotId; }
    public long getSequenceNo() { return sequenceNo; }
    public String getEventType() { return eventType; }
    public BigDecimal getQuantity() { return quantity; }
    public LotUnit getUnit() { return unit; }
    public BigDecimal getInputQuantity() { return inputQuantity; }
    public BigDecimal getLossPercent() { return lossPercent; }
    public UUID getFacilityId() { return facilityId; }
    public UUID getProductionLineId() { return productionLineId; }
    public String getRecordedBy() { return recordedBy; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getMetadataJson() { return metadataJson; }
    public String getPreviousHash() { return previousHash; }
    public String getEventHash() { return eventHash; }
    public UUID getCorrectionOfEventId() { return correctionOfEventId; }
    public boolean isFlagged() { return flagged; }
    public String getFlagReason() { return flagReason; }
}
