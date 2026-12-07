# Live Defence Cheat-Sheet (CSE 444 C12 — 15 Minutes)

## Part 1 — 5-Minute Live Demo Flow
1. **One-Command Startup (C1):** Show `docker compose up -d` running PostgreSQL 17, Redis 7, MinIO, and ThreadTrace Spring Boot 4.0.10 (< 2 GB RAM total).
2. **Public Digital Product Passport + QR (FR7):** Open `http://localhost:8080/passports/DPP-NORDIC-2026-001` — show QR code, fibre composition (60% Organic / 40% Recycled), Origin steps, Certifications, Footprint per piece, and Hash-Chain Verified badge.
3. **DB-Down Resilience Magic (QA4):** Run `docker compose stop postgres`, reload `/passports/DPP-NORDIC-2026-001` → still returns **200 OK** with `Served from Edge Cache` (`X-ThreadTrace-Cache: HIT`)! Then `docker compose start postgres`.
4. **Swagger UI Security & Trace (FR3, FR8, FR10, QA3):**
   - Open `http://localhost:8080/swagger-ui.html`.
   - Authenticate via `POST /api/v1/auth/token` as `brand_verde` → attempt `GET /api/v1/passports/DPP-NORDIC-2026-001/view` → **403 Forbidden** (cross-brand refused!).
   - Authenticate as `admin` → run `GET /api/v1/lots/{id}/trace/backward` and `GET /api/v1/lots/{id}/verify` (`intact: true`).

---

## Part 2 — 5-Minute ADR Walkthrough (Recommended: ADR-001 or ADR-002)
- **If walking through ADR-001 (PostgreSQL Recursive CTE vs. Neo4j):**
  - *Problem:* 6-level split/merge DAG trace < 2s on 200k lots / 2M events inside 8 GB RAM.
  - *Why not Neo4j?* Extra 1.5–2 GB RAM + dual-write consistency risk between events/hash-chain and graph.
  - *Why PostgreSQL?* Single ACID transaction + covering composite indexes `(parent_lot_id, child_lot_id)` & `(child_lot_id, parent_lot_id)` → index-only recursive CTE scans in `< 200 ms`.
- **If walking through ADR-002 (CQRS + Redis Cache-First):**
  - *Problem:* QA4 requires serving public passports even when PostgreSQL is completely down.
  - *Solution:* `PassportService` materializes `public_payload_json` (stripped of confidential fields) into Redis on publish; `AudienceFilteringPassportProxy` checks Redis *before* PostgreSQL; `CertificateExpiredEvent` (Observer) auto-rebuilds and refreshes Redis on expiry.

---

## Part 3 — 5-Minute On-the-Spot Live Code Change (Common Instructor Requests)
| Likely Instructor Request | Exact File to Touch (Zero Ripple Effect!) |
|---|---|
| "Add a new certificate type `FAIR_TRADE` and a new process step `EMBROIDER` with 5% max loss." | **Only** `src/main/resources/application.yml` (`threadtrace.compliance.*` & `threadtrace.footprint.emission-factors`) — **0 Java files edited!** (QA5) |
| "Add a new footprint allocation strategy (e.g., `BY_CARBON_WEIGHT`)." | Add 1 new `@Component` implementing `AllocationStrategy` in `footprint/strategy/` — **0 existing classes edited!** (Open/Closed Principle) |
| "Add a new field `manufacturingYear` to the public passport." | Pass it in `additionalAttributes` map — `passport.html` renders it automatically with **0 edits to `lineage` or `compliance`!** |
| "Add a new ArchUnit rule forbidding `importer` from accessing `passport`." | Add 1 `@Test` method in `ArchitectureRulesTest.java` and run `./mvnw test -Dtest=ArchitectureRulesTest`. |
