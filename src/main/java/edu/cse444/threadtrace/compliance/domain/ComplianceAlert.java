package edu.cse444.threadtrace.compliance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "compliance_alerts")
public class ComplianceAlert {

    @Id
    private UUID id;

    @Column(name = "alert_type", nullable = false, length = 40)
    private String alertType;

    @Column(name = "evidence_id")
    private UUID evidenceId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false, length = 20)
    private String severity = "WARNING";

    @Column(nullable = false)
    private boolean acknowledged = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ComplianceAlert() {}

    public ComplianceAlert(UUID id, String alertType, UUID evidenceId, UUID lotId, String message, String severity) {
        this.id = id != null ? id : UUID.randomUUID();
        this.alertType = alertType;
        this.evidenceId = evidenceId;
        this.lotId = lotId;
        this.message = message;
        this.severity = severity != null ? severity : "WARNING";
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getAlertType() { return alertType; }
    public UUID getEvidenceId() { return evidenceId; }
    public UUID getLotId() { return lotId; }
    public String getMessage() { return message; }
    public String getSeverity() { return severity; }
    public boolean isAcknowledged() { return acknowledged; }
    public Instant getCreatedAt() { return createdAt; }
}
