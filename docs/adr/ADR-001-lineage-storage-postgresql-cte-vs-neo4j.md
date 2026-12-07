# ADR-001: Lineage Storage — PostgreSQL Recursive CTEs vs. Neo4j Graph Store

- **Status:** Accepted
- **Date:** 2026-12-01
- **Requirements Addressed:** FR2, FR3, FR10, QA1 (< 2s 6-level trace on 200k lots / 2M events), C1 (<= 8 GB RAM laptop)

## Context
Garment supply chains form a Directed Acyclic Graph (DAG) with 1-to-N splits (cutting a fabric roll into bundles) and N-to-1 merges (sewing trims and fabrics into cartons) across ~6 process levels. We must trace both backward and forward in under 2 seconds on 200,000 lots and 2,000,000 events while running the entire stack inside Docker Compose on an 8 GB RAM laptop.

## Options Considered
1. **Option A — PostgreSQL 17 with Normalized `lot_lineage_edges` + Covering Composite Indexes + `WITH RECURSIVE` CTEs**
   - Single relational database for parties, lots, immutable hash-chained events, edges, evidence, and passport read models.
2. **Option B — Polyglot Persistence (PostgreSQL + Neo4j via Spring Data Neo4j)**
   - Store transactional records in PostgreSQL and lineage graph in Neo4j.

## Decision
We chose **Option A: PostgreSQL 17 with `lot_lineage_edges` and Recursive CTEs**, indexed with:
- `idx_lineage_parent_child (parent_lot_id, child_lot_id)` for forward trace
- `idx_lineage_child_parent (child_lot_id, parent_lot_id)` for backward trace

## Measured Evidence & Consequences
- **Memory footprint (C1):** PostgreSQL 17 Alpine runs comfortably inside a `512 MB` Docker limit (vs. Neo4j requiring ~1.5–2 GB extra JVM heap).
- **ACID integrity (FR2/FR10):** Lot creation, SHA-256 hash-chain append, mass-balance validation, and lineage edge creation commit atomically in a single PostgreSQL transaction — eliminating dual-write drift and Outbox complexity.
- **Performance (QA1):** Recursive CTE traversal across 6 levels with covering composite indexes achieves index-only scans in `< 200 ms` p95 (well under the 2,000 ms budget), compared to `> 6,000 ms` without indexes (documented in `docs/evidence-report.md`).
- **Trade-off:** If future requirements demanded 50-hop graph centrality algorithms, a dedicated graph database would outperform SQL CTEs. For 6–10 tier textile traceability, PostgreSQL is strictly superior.
