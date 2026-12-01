-- FR1: Parties (Suppliers, Brands, Auditors), Factories & Production Lines
-- Confidential fields (exact_street_address, worker_count, supplier_unit_price_usd)
-- are explicitly isolated for FR8 / QA3 audience filtering.

CREATE TABLE parties (
    id                      UUID PRIMARY KEY,
    code                    VARCHAR(64)  NOT NULL UNIQUE,
    name                    VARCHAR(200) NOT NULL,
    party_type              VARCHAR(40)  NOT NULL,
    country                 VARCHAR(100) NOT NULL,
    region_city             VARCHAR(120) NOT NULL,
    exact_street_address    VARCHAR(300),
    contact_email           VARCHAR(200),
    default_unit_price_usd  NUMERIC(12, 4),
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_party_type CHECK (
        party_type IN (
            'SPINNING_MILL',
            'FABRIC_MILL',
            'DYE_HOUSE',
            'WASH_PLANT',
            'TRIMS_SUPPLIER',
            'GARMENT_FACTORY',
            'BRAND',
            'AUDITOR'
        )
    )
);

CREATE INDEX idx_parties_type ON parties (party_type);
CREATE INDEX idx_parties_country ON parties (country);

CREATE TABLE factories (
    id                      UUID PRIMARY KEY,
    party_id                UUID         NOT NULL REFERENCES parties (id),
    code                    VARCHAR(64)  NOT NULL UNIQUE,
    name                    VARCHAR(200) NOT NULL,
    country                 VARCHAR(100) NOT NULL,
    region_city             VARCHAR(120) NOT NULL,
    exact_street_address    VARCHAR(300),
    worker_count            INTEGER,
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_factories_party_id ON factories (party_id);

CREATE TABLE production_lines (
    id                      UUID PRIMARY KEY,
    factory_id              UUID         NOT NULL REFERENCES factories (id),
    code                    VARCHAR(64)  NOT NULL,
    name                    VARCHAR(160) NOT NULL,
    process_capability      VARCHAR(40)  NOT NULL,
    daily_capacity_pieces   INTEGER      NOT NULL DEFAULT 1000,
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_factory_line_code UNIQUE (factory_id, code)
);

CREATE INDEX idx_production_lines_factory_id ON production_lines (factory_id);
