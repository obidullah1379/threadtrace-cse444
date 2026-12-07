-- QA1 Seeder: Populates 200,000 lots (6 process levels) and 2,000,000 events directly in PostgreSQL
-- Usage: docker exec -i threadtrace-postgres psql -U threadtrace -d threadtrace < scripts/qa1_seed_200k_lots_2m_events.sql

\timing on
BEGIN;

-- 1. Insert 200,000 lots organized as 33,333 chains of 6 process levels (plus 2 extra = 200,000)
INSERT INTO lots (
    id, lot_code, brand_id, style_code, material_type, unit, quantity,
    certified_organic_pct, certified_recycled_pct, status, orphan_flag, created_at, updated_at
)
SELECT
    md5('qa1-lot-' || g)::uuid,
    'QA1-LOT-' || lpad(g::text, 6, '0'),
    '11111111-1111-1111-1111-111111111111'::uuid,
    'ST-BENCH-' || ((g - 1) / 6),
    CASE (g - 1) % 6
        WHEN 0 THEN 'RAW_FIBER'
        WHEN 1 THEN 'FABRIC_ROLL'
        WHEN 2 THEN 'DYED_FABRIC'
        WHEN 3 THEN 'CUT_PANEL'
        WHEN 4 THEN 'SEWN_GARMENT'
        ELSE 'PACKED_CARTON'
    END,
    CASE WHEN (g - 1) % 6 < 4 THEN 'KG' ELSE 'PIECES' END,
    100.0000,
    60.00,
    40.00,
    CASE WHEN (g - 1) % 6 = 5 THEN 'SHIPPED' ELSE 'IN_PROCESS' END,
    FALSE,
    NOW(),
    NOW()
FROM generate_series(1, 200000) AS g
ON CONFLICT (lot_code) DO NOTHING;

-- 2. Insert 166,665 lineage edges linking level 0 -> 1 -> 2 -> 3 -> 4 -> 5 (6 levels per chain)
INSERT INTO lot_lineage_edges (id, parent_lot_id, child_lot_id, allocated_quantity, allocated_ratio, created_at)
SELECT
    md5('qa1-edge-' || g)::uuid,
    md5('qa1-lot-' || g)::uuid,
    md5('qa1-lot-' || (g + 1))::uuid,
    95.0000,
    1.000000,
    NOW()
FROM generate_series(1, 199999) AS g
WHERE (g % 6) <> 0
ON CONFLICT DO NOTHING;

-- 3. Insert 2,000,000 immutable events (10 events per lot x 200,000 lots)
INSERT INTO lot_events (
    id, lot_id, sequence_no, event_type, quantity, unit, input_quantity, loss_percent,
    recorded_by, occurred_at, previous_hash, event_hash, flagged
)
SELECT
    md5('qa1-ev-' || l || '-' || s)::uuid,
    md5('qa1-lot-' || l)::uuid,
    s,
    CASE s
        WHEN 1 THEN 'RECEIVE'
        WHEN 2 THEN 'DYE'
        WHEN 3 THEN 'CUT'
        WHEN 4 THEN 'SEW'
        WHEN 5 THEN 'WASH'
        WHEN 6 THEN 'FINISH'
        WHEN 7 THEN 'PACK'
        WHEN 8 THEN 'SHIP'
        ELSE 'CORRECTION'
    END,
    100.0000,
    'KG',
    100.0000,
    0.00,
    'qa1-seeder',
    NOW() - ((10 - s) || ' hours')::interval,
    repeat('0', 64),
    repeat(md5('h-' || l || '-' || s), 2),
    FALSE
FROM generate_series(1, 200000) AS l
CROSS JOIN generate_series(1, 10) AS s
ON CONFLICT (lot_id, sequence_no) DO NOTHING;

COMMIT;

ANALYZE lots;
ANALYZE lot_lineage_edges;
ANALYZE lot_events;

SELECT
    (SELECT count(*) FROM lots) AS total_lots,
    (SELECT count(*) FROM lot_lineage_edges) AS total_edges,
    (SELECT count(*) FROM lot_events) AS total_events;
