package edu.cse444.threadtrace.compliance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "evidence_documents")
public class EvidenceDocument {

    public enum Status { ACTIVE, EXPIRING_SOON, EXPIRED, REVOKED }

    @Id
    private UUID id;

    @Column(name = "party_id")
    private UUID partyId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(name = "certificate_type", nullable = false, length = 64)
    private String certificateType;

    @Column(name = "certificate_number", nullable = false, length = 120)
    private String certificateNumber;

    @Column(nullable = false, length = 200)
    private String issuer;

    @Column(nullable = false, length = 300)
    private String scope;

    @Column(name = "claim_type", nullable = false, length = 40)
    private String claimType;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @Column(name = "storage_key", nullable = false, length = 300)
    private String storageKey;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 120)
    private String contentType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "sha256_checksum", nullable = false, length = 64)
    private String sha256Checksum;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status = Status.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EvidenceDocument() {}

    public EvidenceDocument(UUID id, UUID partyId, UUID lotId, String certificateType, String certificateNumber,
                            String issuer, String scope, String claimType, LocalDate validFrom, LocalDate validUntil,
                            String storageKey, String originalFilename, String contentType, long fileSizeBytes,
                            String sha256Checksum, Status status) {
        this.id = id != null ? id : UUID.randomUUID();
        this.partyId = partyId;
        this.lotId = lotId;
        this.certificateType = certificateType;
        this.certificateNumber = certificateNumber;
        this.issuer = issuer;
        this.scope = scope;
        this.claimType = claimType;
        this.validFrom = validFrom;
        this.validUntil = validUntil;
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.fileSizeBytes = fileSizeBytes;
        this.sha256Checksum = sha256Checksum;
        this.status = status != null ? status : Status.ACTIVE;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
    }

    public boolean isValidOn(LocalDate date) {
        return status != Status.EXPIRED && status != Status.REVOKED
                && !date.isBefore(validFrom) && !date.isAfter(validUntil);
    }

    public UUID getId() { return id; }
    public UUID getPartyId() { return partyId; }
    public UUID getLotId() { return lotId; }
    public String getCertificateType() { return certificateType; }
    public String getCertificateNumber() { return certificateNumber; }
    public String getIssuer() { return issuer; }
    public String getScope() { return scope; }
    public String getClaimType() { return claimType; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidUntil() { return validUntil; }
    public String getStorageKey() { return storageKey; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public String getSha256Checksum() { return sha256Checksum; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setStatus(Status status) { this.status = status; }
}
