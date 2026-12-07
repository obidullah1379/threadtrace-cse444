-- FR2, FR3, FR4, FR10: Lots, Immutable Hash-Chained Events & Lineage DAG Edges

CREATE TABLE lots (
    id                      UUID         PRIMARY KEY,
    lot_code                VARCHAR(80)  NOT NULL UNIQUE,
    brand_id                UUID         NOT NULL,
    style_code              VARCHAR(80),
    material_type           VARCHAR(80)  NOT NULL,
    unit                    VARCHAR(20)  NOT NULL,
    quantity                NUMERIC(14, 4) NOT NULL,
    certified_organic_pct   NUMERIC(5, 2)  NOT NULL DEFAULT 0.00,
    certified_recycled_pct  NUMERIC(5, 2)  NOT NULL DEFAULT 0.00,
    status                  VARCHAR(24)  NOT NULL DEFAULT 'CREATED',
    supplier_party_id       UUID         REFERENCES parties (id),
    factory_id              UUID         REFERENCES factories (id),
    production_line_id      UUID         REFERENCES production_lines (id),
    orphan_flag             BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_lot_unit CHECK (unit IN ('KG', 'PIECES', 'CARTONS')),
    CONSTRAINT chk_lot_status CHECK (status IN ('CREATED', 'IN_PROCESS', 'PACKED', 'SHIPPED', 'FLAGGED', 'QUARANTINED'))
);

CREATE INDEX idx_lots_brand_id ON lots (brand_id);
CREATE INDEX idx_lots_style_code ON lots (style_code);
CREATE INDEX idx_lots_status ON lots (status);

CREATE TABLE lot_events (
    id                      UUID         PRIMARY KEY,
    lot_id                  UUID         NOT NULL REFERENCES lots (id),
    sequence_no             BIGINT       NOT NULL,
    event_type              VARCHAR(32)  NOT NULL,
    quantity                NUMERIC(14, 4) NOT NULL,
    unit                    VARCHAR(20)  NOT NULL,
    input_quantity          NUMERIC(14, 4),
    loss_percent            NUMERIC(6, 2),
    facility_id             UUID         REFERENCES factories (id),
    production_line_id      UUID         REFERENCES production_lines (id),
    recorded_by             VARCHAR(120) NOT NULL,
    occurred_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    metadata_json           TEXT,
    previous_hash           VARCHAR(64)  NOT NULL,
    event_hash              VARCHAR(64)  NOT NULL,
    correction_of_event_id  UUID         REFERENCES lot_events (id),
    flagged                 BOOLEAN      NOT NULL DEFAULT FALSE,
    flag_reason             VARCHAR(500),
    CONSTRAINT uq_lot_event_seq UNIQUE (lot_id, sequence_no),
    CONSTRAINT chk_event_unit CHECK (unit IN ('KG', 'PIECES', 'CARTONS'))
);

CREATE INDEX idx_lot_events_lot_id ON lot_events (lot_id);
CREATE INDEX idx_lot_events_type ON lot_events (event_type);
CREATE INDEX idx_lot_events_occurred_at ON lot_events (occurred_at);

CREATE TABLE lot_lineage_edges (
    id                      UUID           PRIMARY KEY,
    parent_lot_id           UUID           NOT NULL REFERENCES lots (id),
    child_lot_id            UUID           NOT NULL REFERENCES lots (id),
    event_id                UUID           REFERENCES lot_events (id),
    allocated_quantity      NUMERIC(14, 4) NOT NULL,
    allocated_ratio         NUMERIC(8, 6)  NOT NULL DEFAULT 1.000000,
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_no_self_edge CHECK (parent_lot_id <> child_lot_id)
);

-- Covering composite indexes for QA1 (<2s 6-level recursive CTE on 200k lots / 2M events)
CREATE INDEX idx_lineage_parent_child ON lot_lineage_edges (parent_lot_id, child_lot_id);
CREATE INDEX idx_lineage_child_parent ON lot_lineage_edges (child_lot_id, parent_lot_id);
