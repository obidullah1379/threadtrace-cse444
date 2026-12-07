# ADR-002: CQRS Read Models & Cache-First Redis Delivery for Public Passports

- **Status:** Accepted
- **Date:** 2026-12-07
- **Requirements Addressed:** FR7, FR8, QA3, QA4 (mobile < 2s & DB-down survival)

## Context
Computing a Digital Product Passport requires traversing the lineage DAG, summing environmental footprints via emission factors, validating active non-expired certificates, and verifying the SHA-256 hash chain. Performing all of this dynamically on every consumer QR scan would overload PostgreSQL and completely fail QA4 when PostgreSQL is unavailable.

## Options Considered
1. **Option A — Compute-on-Read (Direct JOINs on every GET `/passports/{code}`)**
   - Simple, always fresh, but fails completely when PostgreSQL is down and adds latency on mobile.
2. **Option B — CQRS Pre-Computed Versioned Snapshots + Redis Cache-Aside + HTTP `ETag` / `Cache-Control`**
   - Write Side records immutable events; `PassportService` materializes both `full_payload_json` and a strictly sanitized `public_payload_json` into `digital_product_passports` AND immediately pushes the public snapshot + ETag to Redis.
   - `AudienceFilteringPassportProxy.getPublicPassport()` reads Redis **first**, touching PostgreSQL only on cache miss.

## Decision
We chose **Option B: CQRS Read Models + Cache-First Redis Delivery + HTTP ETag**.

## Measured Evidence & Consequences
- **DB-Down Resilience (QA4):** Verified via `PassportBuilderAndProxyTest` (`verifyNoInteractions(passportRepository)` on cache hit) and `scripts/qa4_db_down_cache_test.ps1` (`docker compose stop postgres` → HTTP `200 OK`, `X-ThreadTrace-Cache: HIT`).
- **Mobile Speed (QA4):** Lightweight Thymeleaf HTML (`passport.html` ~5 KB uncompressed, ~2 KB gzipped) + Redis sub-10 ms read easily loads under 2 seconds even on 3G throttled connections.
- **Security (QA3):** Only `toPublicProjection()` JSON is ever written to Redis, making accidental leakage of supplier pricing or worker counts structurally impossible.
- **Trade-off:** Certificate expiry must trigger `CertificateExpiredEvent` (`PassportService.onCertificateExpired`) to rebuild a new passport version and refresh Redis.
