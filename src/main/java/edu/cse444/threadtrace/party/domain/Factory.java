package edu.cse444.threadtrace.party.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "factories")
public class Factory {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "party_id", nullable = false)
    private Party party;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 100)
    private String country;

    @Column(name = "region_city", nullable = false, length = 120)
    private String regionCity;

    /** Confidential: never exposed in PUBLIC audience views (FR8, QA3). */
    @Column(name = "exact_street_address", length = 300)
    private String exactStreetAddress;

    /** Confidential: worker count, never exposed in PUBLIC audience views (FR8, QA3). */
    @Column(name = "worker_count")
    private Integer workerCount;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Factory() {}

    public Factory(UUID id, Party party, String code, String name, String country, String regionCity,
                   String exactStreetAddress, Integer workerCount) {
        this.id = id != null ? id : UUID.randomUUID();
        this.party = party;
        this.code = code;
        this.name = name;
        this.country = country;
        this.regionCity = regionCity;
        this.exactStreetAddress = exactStreetAddress;
        this.workerCount = workerCount;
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
    public Party getParty() { return party; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getCountry() { return country; }
    public String getRegionCity() { return regionCity; }
    public String getExactStreetAddress() { return exactStreetAddress; }
    public Integer getWorkerCount() { return workerCount; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
