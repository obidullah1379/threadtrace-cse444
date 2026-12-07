package edu.cse444.threadtrace.passport.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "digital_product_passports")
public class DigitalProductPassport {

    @Id
    private UUID id;

    @Column(name = "passport_code", nullable = false, length = 80)
    private String passportCode;

    @Column(nullable = false)
    private int version;

    @Column(name = "lot_id", nullable = false)
    private UUID lotId;

    @Column(name = "brand_id", nullable = false)
    private UUID brandId;

    @Column(name = "style_code", nullable = false, length = 80)
    private String styleCode;

    @Column(name = "shipment_ref", nullable = false, length = 120)
    private String shipmentRef;

    @Column(name = "is_latest", nullable = false)
    private boolean latest = true;

    @Column(name = "full_payload_json", nullable = false, columnDefinition = "TEXT")
    private String fullPayloadJson;

    @Column(name = "public_payload_json", nullable = false, columnDefinition = "TEXT")
    private String publicPayloadJson;

    @Column(nullable = false, length = 64)
    private String etag;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DigitalProductPassport() {}

    public DigitalProductPassport(UUID id, String passportCode, int version, UUID lotId, UUID brandId,
                                  String styleCode, String shipmentRef, boolean latest,
                                  String fullPayloadJson, String publicPayloadJson, String etag) {
        this.id = id != null ? id : UUID.randomUUID();
        this.passportCode = passportCode;
        this.version = version;
        this.lotId = lotId;
        this.brandId = brandId;
        this.styleCode = styleCode;
        this.shipmentRef = shipmentRef;
        this.latest = latest;
        this.fullPayloadJson = fullPayloadJson;
        this.publicPayloadJson = publicPayloadJson;
        this.etag = etag;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getPassportCode() { return passportCode; }
    public int getVersion() { return version; }
    public UUID getLotId() { return lotId; }
    public UUID getBrandId() { return brandId; }
    public String getStyleCode() { return styleCode; }
    public String getShipmentRef() { return shipmentRef; }
    public boolean isLatest() { return latest; }
    public String getFullPayloadJson() { return fullPayloadJson; }
    public String getPublicPayloadJson() { return publicPayloadJson; }
    public String getEtag() { return etag; }
    public Instant getCreatedAt() { return createdAt; }
    public void setLatest(boolean latest) { this.latest = latest; }
}
