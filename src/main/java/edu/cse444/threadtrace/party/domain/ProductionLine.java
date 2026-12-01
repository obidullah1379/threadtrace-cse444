package edu.cse444.threadtrace.party.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "production_lines")
public class ProductionLine {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "factory_id", nullable = false)
    private Factory factory;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "process_capability", nullable = false, length = 40)
    private String processCapability;

    @Column(name = "daily_capacity_pieces", nullable = false)
    private int dailyCapacityPieces = 1000;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProductionLine() {}

    public ProductionLine(UUID id, Factory factory, String code, String name, String processCapability, int dailyCapacityPieces) {
        this.id = id != null ? id : UUID.randomUUID();
        this.factory = factory;
        this.code = code;
        this.name = name;
        this.processCapability = processCapability;
        this.dailyCapacityPieces = dailyCapacityPieces;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Factory getFactory() { return factory; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getProcessCapability() { return processCapability; }
    public int getDailyCapacityPieces() { return dailyCapacityPieces; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
