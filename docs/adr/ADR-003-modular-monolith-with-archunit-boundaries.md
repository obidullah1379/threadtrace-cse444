# ADR-003: Modular Monolith with ArchUnit-Enforced Boundaries

- **Status:** Accepted
- **Date:** 2026-12-01
- **Requirements Addressed:** C1 (<= 8 GB RAM), C6 (Architecture rules as tests), QA5 (Adaptability), C10 (Checkpoint change request)

## Context
ThreadTrace spans 6 cohesive domains: `party`, `lineage`, `compliance`, `footprint`, `passport`, and `importer`. Splitting them into 6 separate Spring Boot microservices would consume > 4 GB RAM just in JVM overhead, require distributed transactions for mass balance + hash chains, and slow down local development and live defence changes (C12).

## Options Considered
1. **Option A — 6 Separate Microservices**
   - Independent deployment, but heavy RAM usage, network latency on trace/footprint roll-ups, and complex distributed transactions.
2. **Option B — Unstructured Layered Monolith (`controllers/`, `services/`, `repositories/`)**
   - Fast initially, but quickly degrades into a "Big Ball of Mud" where passport changes break lineage code.
3. **Option C — Package-by-Feature Modular Monolith Enforced by ArchUnit (`ArchitectureRulesTest`)**
   - Single Spring Boot 4.0.10 deployable with strict directional dependencies verified automatically on every Maven build and GitHub Actions CI run.

## Decision
We chose **Option C: Modular Monolith with ArchUnit**.

## Measured Evidence & Consequences
- **Automated Enforcement (C6):** 5 ArchUnit rules in `ArchitectureRulesTest` verify that `domain` never depends on `web/service/repository`, `web` never touches `repository`, `shared` and `party` remain independent, and `lineage`/`compliance` never depend on `passport` or `importer` (guaranteeing QA5).
- **Resource Efficiency (C1):** Entire Spring Boot app runs in `768 MB` memory limit, total Docker Compose stack `< 1.7 GB`.
- **Change Agility (C10/C12):** New features or checkpoint change requests can be added as new beans/strategies without touching unrelated modules.
