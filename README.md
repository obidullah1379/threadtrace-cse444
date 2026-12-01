# ThreadTrace — Garment Supply-Chain Traceability & Digital Product Passports

**Course:** CSE 444 — Software Architecture and Design Patterns  
**Project:** Project 4 — ThreadTrace  
**Stack:** Java 21 LTS · Spring Boot 4.0.10 · PostgreSQL 17 · Redis 7 · MinIO · Docker Compose

## Quick Start (One Command — C1)

```bash
cp .env.example .env
docker compose up --build
```

- **Swagger / OpenAPI UI:** `http://localhost:8080/swagger-ui.html`
- **Health & Readiness:** `http://localhost:8080/actuator/health`
- **Public Passport Example:** `http://localhost:8080/passports/{passportCode}`

## Modular Architecture

```text
edu.cse444.threadtrace
├── shared        # Config properties, RFC 9457 ProblemDetail, Security/JWT, Observability
├── party         # FR1: Suppliers, Factories & Production Lines
├── lineage       # FR2, FR3, FR10: Immutable Lot Events, Hash Chain, Split/Merge, Traceability
├── compliance    # FR4, FR5: Mass Balance, Certified Claim Caps, Evidence & Expiry Alerts
├── footprint     # FR6: Water / Energy / CO2e Roll-up (Visitor + Strategy)
├── passport      # FR7, FR8, QA4: Versioned Passports, QR Codes, Audience Proxy, Redis Cache
└── importer      # FR9: Spring Batch CSV & Excel Factory Imports
```

## Documentation (`docs/`)
- Architecture Decision Records (`docs/adr/`)
- C4 Diagrams & Utility Tree (`docs/architecture/`)
- Design Pattern Justification (`docs/patterns.md`)
- QA1–QA5 Evidence Report (`docs/evidence-report.md`)
- AI-Usage Log (`docs/ai-usage-log.md`)
