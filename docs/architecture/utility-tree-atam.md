# Quality Attribute Utility Tree & Mini-ATAM Analysis (CSE 444 C7)

## 1. Utility Tree (8 Prioritized Scenarios)

Priority Notation: `(Business Importance, Architectural Difficulty)` — `H = High`, `M = Medium`, `L = Low`.

```text
Utility (ThreadTrace)
├── Performance (QA1)
│   ├── [H, H] S1: 6-level backward trace across 200,000 lots & 2,000,000 events completes in < 2,000 ms (p95)
│   └── [H, M] S2: 6-level forward trace from a failed fabric lot to all affected shipments completes in < 2,000 ms (p95)
├── Integrity & Correctness (QA2, FR10)
│   ├── [H, H] S3: Any planted defect (cutting loss > 12%, over-claimed recycled %, expired cert, orphan lot) is 100% detected and zero unsupported claims appear in any passport
│   └── [H, M] S4: Manual SQL tampering of any historical lot_event row is 100% detected by GET /api/v1/lots/{id}/verify
├── Security & Confidentiality (QA3, FR8)
│   ├── [H, H] S5: Automated scan of all public HTML/JSON passport endpoints finds 0 confidential fields (supplier price, exact address, worker count)
│   └── [H, M] S6: 100% of cross-brand API requests (Brand B token accessing Brand A lot/passport) are refused with HTTP 403
├── Availability & Resilience (QA4)
│   └── [H, H] S7: Public passport page loads in < 2,000 ms on throttled mobile and continues returning HTTP 200 from Redis cache when PostgreSQL is stopped
└── Modifiability & Adaptability (QA5, C10)
    └── [M, M] S8: Adding a new certificate type, process step, or emission factor requires only YAML/env configuration (0 Java edits); adding a new passport field requires 0 edits to lineage or mass-balance modules
```

---

## 2. Sensitivity Points & Trade-off Points (Mini-ATAM)

### Sensitivity Points
1. **SP-1 (`lot_lineage_edges` Composite Indexes):** Trace latency (S1/S2) is highly sensitive to covering B-tree indexes `(parent_lot_id, child_lot_id)` and `(child_lot_id, parent_lot_id)`. Dropping these indexes degrades 6-level recursive CTE latency from ~120 ms to > 6,000 ms (sequential scan on 166k+ edges).
2. **SP-2 (Public Passport Snapshot Pre-Computation & Redis TTL):** Availability during database outages (S7) is directly sensitive to writing the sanitized public JSON snapshot to Redis immediately upon passport publication and checking Redis *before* touching PostgreSQL.
3. **SP-3 (Observer Event Propagation on Expiry):** Claim correctness (S3) depends on `CertificateExpiredEvent` synchronously regenerating affected passport versions and overwriting the Redis cache entry so stale claims are never served.

### Trade-off Points
1. **TP-1 (Single PostgreSQL vs. Neo4j Polyglot — ADR-001):**
   - *Improves:* Operational simplicity, ACID consistency (events + hash chain + edges in one transaction), and 8 GB RAM compliance (C1).
   - *Trades off:* Deep graph analytics beyond ~15 hops (acceptable because RMG supply chains span 6–8 tiers).
2. **TP-2 (Cache-First Public Passport Read — ADR-002):**
   - *Improves:* Availability during DB outages (QA4) and sub-50 ms mobile response time.
   - *Trades off:* Brief eventual consistency window if a DB row is modified directly outside `PassportService` (mitigated by versioned writes + `ETag` + `CertificateExpiredEvent` cache refresh).
3. **TP-3 (Strict `BLOCK` vs. `FLAG` Mass-Balance Strategy — FR4):**
   - *Improves:* In `FLAG` mode, factory floor throughput never halts on dirty ERP imports while still blocking unsupported claims from passports.
   - *Trades off:* Requires auditors to review flagged lots before shipment (`LotStateMachine` blocks `SHIP` on `FLAGGED` lots).
