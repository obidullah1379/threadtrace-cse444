# ADR-004: Hexagonal Evidence Storage Port (MinIO vs. Local Disk Adapter)

- **Status:** Accepted
- **Date:** 2026-12-07
- **Requirements Addressed:** FR5 (Evidence certificates/test reports), C1 (No paid cloud services), C2 (Profile-driven config), C8 (Adapter Pattern)

## Context
Suppliers and factories upload PDF certificates (GOTS, GRS, OEKO-TEX) and lab test reports. Storing large binary blobs inside PostgreSQL bloats backups and degrades trace query cache hit ratios, while hardcoding AWS S3 violates C1 (no paid cloud services).

## Options Considered
1. **Option A — Store PDFs as PostgreSQL `BYTEA` columns**
   - Bloats relational database and hurts buffer pool efficiency.
2. **Option B — Direct MinIO SDK calls inside `EvidenceService`**
   - Couples domain logic to MinIO, breaking unit tests and local dev without MinIO.
3. **Option C — Hexagonal `EvidenceStoragePort` Interface with `LocalDiskStorageAdapter` and `MinioStorageAdapter`**
   - Selected via `@ConditionalOnProperty(name = "threadtrace.storage.mode")`: `local` for fast unit/CI tests, `minio` for `docker` profile.

## Decision
We chose **Option C: Hexagonal `EvidenceStoragePort` with Profile-Switched Adapters**.

## Measured Evidence & Consequences
- **Testability (C5):** Integration tests and GitHub Actions CI run cleanly in `local` mode without needing an extra MinIO container, while `docker compose up` activates `MinioStorageAdapter` (`docker` profile).
- **Integrity (FR5):** SHA-256 checksums of uploaded files are stored in `evidence_documents.sha256_checksum` alongside the storage key.
- **Trade-off:** Requires keeping the `EvidenceStoragePort` interface minimal (`store` and `load`) so both adapters behave identically.
