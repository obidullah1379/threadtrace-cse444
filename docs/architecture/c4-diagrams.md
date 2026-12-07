# C4 Architecture Diagrams — ThreadTrace (CSE 444 C7)

## Level 1 — System Context Diagram

```mermaid
flowchart TB
    Consumer["Consumer / Retail Buyer\n(Scans QR code on garment label)"]
    Brand["EU Apparel Brand\n(Reviews own supplier lineage & claims)"]
    Auditor["Compliance Auditor\n(Inspects full evidence, pricing, worker counts & hash chain)"]
    FactoryStaff["RMG Factory Ops / ERP\n(Records lot events & uploads daily CSV/Excel reports)"]

    System["ThreadTrace Platform\n(Garment Supply-Chain Traceability &\nEU Digital Product Passports)"]

    Consumer -->|"Views public DPP HTML/JSON & QR"| System
    Brand -->|"JWT-authenticated brand-scoped queries"| System
    Auditor -->|"Full audit inspection & /verify integrity"| System
    FactoryStaff -->|"Logs lot splits/merges, uploads certificates & CSV/XLSX"| System
```

---

## Level 2 — Container Diagram

```mermaid
flowchart TB
    subgraph Users["External Actors"]
        U1["Consumer Browser / Mobile"]
        U2["Brand / Auditor / Factory Clients"]
    end

    subgraph DockerHost["Docker Compose Host (<= 8 GB RAM Budget)"]
        App["ThreadTrace Spring Boot 4.0.10 App\nJava 21 LTS · Virtual Threads · MVC + Thymeleaf\nREST API + JWT Resource Server (768 MB limit)"]
        PG[("PostgreSQL 17 Alpine\nImmutable lot_events, lot_lineage_edges,\nFlyway V1-V4, Read Models (512 MB limit)")]
        Redis[("Redis 7 Alpine\nPre-rendered Public Passport Cache\nDB-Down Resilience (192 MB limit)")]
        MinIO[("MinIO Object Storage\nS3-Compatible Certificate & Lab Report Files\n(256 MB limit)")]
    end

    U1 -->|"HTTPS/HTTP GET /passports/{code} + ETag"| App
    U2 -->|"REST JSON + JWT Bearer Token"| App
    App -->|"JDBC / JPA + Recursive CTEs"| PG
    App -->|"Cache-Aside Reads/Writes"| Redis
    App -->|"S3 API via EvidenceStoragePort"| MinIO
```

---

## Level 3 — Component Diagram (Inside ThreadTrace Spring Boot App)

```mermaid
flowchart LR
    subgraph Shared["shared Module"]
        SEC["SecurityConfig + JwtService\nCurrentUserService"]
        ERR["GlobalExceptionHandler\n(RFC 9457 ProblemDetail)"]
        CFG["ThreadTraceProperties\n(@Validated QA5 Config)"]
    end

    subgraph Party["party Module (FR1)"]
        PC["PartyController"] --> PS["PartyService"] --> PR["Party / Factory / Line Repos"]
    end

    subgraph Lineage["lineage Module (FR2, FR3, FR10)"]
        LC["LineageController"] --> LS["LineageService"]
        LS --> SM["LotStateMachine (State)"]
        LS --> HC["HashChainService (SHA-256)"]
        LS --> COMP["LotComponent (Composite)"]
        LS --> LR["Lot / Event / Edge Repos\n(Recursive CTE)"]
    end

    subgraph Compliance["compliance Module (FR4, FR5)"]
        EC["EvidenceController"] --> ES["EvidenceService"]
        MB["MassBalanceValidator\n(Block/Flag Strategy)"]
        ES --> SP["EvidenceStoragePort\n(Local / MinIO Adapter)"]
        ES -.->|"Observer Events"| AL["ExpiryAlertListener"]
    end

    subgraph Footprint["footprint Module (FR6)"]
        FC["FootprintController"] --> FS["FootprintService"]
        FS --> FV["FootprintRollupVisitor (Visitor)"]
        FS --> AS["AllocationStrategy\n(BY_MASS / BY_PIECE_COUNT)"]
    end

    subgraph Passport["passport Module (FR7, FR8, QA4)"]
        PAC["PassportApiController &\nPublicPassportWebController"] --> PROXY["AudienceFilteringPassportProxy\n(Proxy + Brand Scoping)"]
        PROXY --> CACHE["PassportCacheService (Redis)"]
        PAC --> PSVC["PassportService\n(Builder + Expiry Observer)"]
        PAC --> QR["QrCodeService (ZXing)"]
    end

    subgraph Importer["importer Module (FR9)"]
        IC["BulkImportController"] --> IS["FactoryBulkImportService"]
        IS --> ADP["Csv / Excel Import Adapters"]
    end

    LS --> MB
    IS --> LS
    FS --> LS
    PSVC --> LS
    PSVC --> ES
    PSVC --> FS
    ES -.->|"CertificateExpiredEvent"| PSVC
```
