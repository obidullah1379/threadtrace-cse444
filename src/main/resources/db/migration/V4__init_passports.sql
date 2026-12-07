-- FR7, FR8, QA4: Versioned Digital Product Passports (CQRS Read Model Snapshots)

CREATE TABLE digital_product_passports (
    id                  UUID         PRIMARY KEY,
    passport_code       VARCHAR(80)  NOT NULL,
    version             INTEGER      NOT NULL,
    lot_id              UUID         NOT NULL REFERENCES lots (id),
    brand_id            UUID         NOT NULL,
    style_code          VARCHAR(80)  NOT NULL,
    shipment_ref        VARCHAR(120) NOT NULL,
    is_latest           BOOLEAN      NOT NULL DEFAULT TRUE,
    full_payload_json   TEXT         NOT NULL,
    public_payload_json TEXT         NOT NULL,
    etag                VARCHAR(64)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_passport_code_version UNIQUE (passport_code, version)
);

CREATE INDEX idx_passport_code_latest ON digital_product_passports (passport_code, is_latest);
CREATE INDEX idx_passport_lot_id ON digital_product_passports (lot_id);
CREATE INDEX idx_passport_brand_id ON digital_product_passports (brand_id);
