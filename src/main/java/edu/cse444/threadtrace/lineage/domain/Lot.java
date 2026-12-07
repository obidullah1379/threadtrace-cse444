package edu.cse444.threadtrace.lineage.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lots")
public class Lot {

    @Id
    private UUID id;

    @Column(name = "lot_code", nullable = false, unique = true, length = 80)
    private String lotCode;

    @Column(name = "brand_id", nullable = false)
    private UUID brandId;

    @Column(name = "style_code", length = 80)
    private String styleCode;

    @Column(name = "material_type", nullable = false, length = 80)
    private String materialType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LotUnit unit;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal quantity;

    @Column(name = "certified_organic_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal certifiedOrganicPct = BigDecimal.ZERO;

    @Column(name = "certified_recycled_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal certifiedRecycledPct = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private LotStatus status = LotStatus.CREATED;

    @Column(name = "supplier_party_id")
    private UUID supplierPartyId;

    @Column(name = "factory_id")
    private UUID factoryId;

    @Column(name = "production_line_id")
    private UUID productionLineId;

    @Column(name = "orphan_flag", nullable = false)
    private boolean orphanFlag = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Lot() {}

    public Lot(UUID id, String lotCode, UUID brandId, String styleCode, String materialType,
               LotUnit unit, BigDecimal quantity, BigDecimal certifiedOrganicPct, BigDecimal certifiedRecycledPct,
               UUID supplierPartyId, UUID factoryId, UUID productionLineId) {
        this.id = id != null ? id : UUID.randomUUID();
        this.lotCode = lotCode;
        this.brandId = brandId;
        this.styleCode = styleCode;
        this.materialType = materialType;
        this.unit = unit;
        this.quantity = quantity;
        this.certifiedOrganicPct = certifiedOrganicPct != null ? certifiedOrganicPct : BigDecimal.ZERO;
        this.certifiedRecycledPct = certifiedRecycledPct != null ? certifiedRecycledPct : BigDecimal.ZERO;
        this.supplierPartyId = supplierPartyId;
        this.factoryId = factoryId;
        this.productionLineId = productionLineId;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getLotCode() { return lotCode; }
    public UUID getBrandId() { return brandId; }
    public String getStyleCode() { return styleCode; }
    public String getMaterialType() { return materialType; }
    public LotUnit getUnit() { return unit; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getCertifiedOrganicPct() { return certifiedOrganicPct; }
    public BigDecimal getCertifiedRecycledPct() { return certifiedRecycledPct; }
    public LotStatus getStatus() { return status; }
    public UUID getSupplierPartyId() { return supplierPartyId; }
    public UUID getFactoryId() { return factoryId; }
    public UUID getProductionLineId() { return productionLineId; }
    public boolean isOrphanFlag() { return orphanFlag; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setStatus(LotStatus status) { this.status = status; }
    public void setOrphanFlag(boolean orphanFlag) { this.orphanFlag = orphanFlag; }
    public void setCertifiedOrganicPct(BigDecimal pct) { this.certifiedOrganicPct = pct; }
    public void setCertifiedRecycledPct(BigDecimal pct) { this.certifiedRecycledPct = pct; }
}
