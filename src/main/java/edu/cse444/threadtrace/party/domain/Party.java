package edu.cse444.threadtrace.party.domain;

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
@Table(name = "parties")
public class Party {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "party_type", nullable = false, length = 40)
    private PartyType partyType;

    @Column(nullable = false, length = 100)
    private String country;

    @Column(name = "region_city", nullable = false, length = 120)
    private String regionCity;

    /** Confidential: never exposed in PUBLIC audience views (FR8, QA3). */
    @Column(name = "exact_street_address", length = 300)
    private String exactStreetAddress;

    @Column(name = "contact_email", length = 200)
    private String contactEmail;

    /** Confidential: supplier pricing, never exposed in PUBLIC audience views (FR8, QA3). */
    @Column(name = "default_unit_price_usd", precision = 12, scale = 4)
    private BigDecimal defaultUnitPriceUsd;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Party() {}

    public Party(UUID id, String code, String name, PartyType partyType, String country, String regionCity,
                 String exactStreetAddress, String contactEmail, BigDecimal defaultUnitPriceUsd) {
        this.id = id != null ? id : UUID.randomUUID();
        this.code = code;
        this.name = name;
        this.partyType = partyType;
        this.country = country;
        this.regionCity = regionCity;
        this.exactStreetAddress = exactStreetAddress;
        this.contactEmail = contactEmail;
        this.defaultUnitPriceUsd = defaultUnitPriceUsd;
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
    public String getCode() { return code; }
    public String getName() { return name; }
    public PartyType getPartyType() { return partyType; }
    public String getCountry() { return country; }
    public String getRegionCity() { return regionCity; }
    public String getExactStreetAddress() { return exactStreetAddress; }
    public String getContactEmail() { return contactEmail; }
    public BigDecimal getDefaultUnitPriceUsd() { return defaultUnitPriceUsd; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
