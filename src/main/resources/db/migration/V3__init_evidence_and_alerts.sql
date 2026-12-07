-- FR5: Evidence Certificates, Test Reports & Expiry Compliance Alerts

CREATE TABLE evidence_documents (
    id                  UUID         PRIMARY KEY,
    party_id            UUID         REFERENCES parties (id),
    lot_id              UUID         REFERENCES lots (id),
    certificate_type    VARCHAR(64)  NOT NULL,
    certificate_number  VARCHAR(120) NOT NULL,
    issuer              VARCHAR(200) NOT NULL,
    scope               VARCHAR(300) NOT NULL,
    claim_type          VARCHAR(40)  NOT NULL,
    valid_from          DATE         NOT NULL,
    valid_until         DATE         NOT NULL,
    storage_key         VARCHAR(300) NOT NULL,
    original_filename   VARCHAR(255) NOT NULL,
    content_type        VARCHAR(120) NOT NULL,
    file_size_bytes     BIGINT       NOT NULL,
    sha256_checksum     VARCHAR(64)  NOT NULL,
    status              VARCHAR(24)  NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_evidence_status CHECK (status IN ('ACTIVE', 'EXPIRING_SOON', 'EXPIRED', 'REVOKED'))
);

CREATE INDEX idx_evidence_lot_id ON evidence_documents (lot_id);
CREATE INDEX idx_evidence_party_id ON evidence_documents (party_id);
CREATE INDEX idx_evidence_valid_until ON evidence_documents (valid_until);
CREATE INDEX idx_evidence_claim_status ON evidence_documents (claim_type, status);

CREATE TABLE compliance_alerts (
    id              UUID         PRIMARY KEY,
    alert_type      VARCHAR(40)  NOT NULL,
    evidence_id     UUID         REFERENCES evidence_documents (id),
    lot_id          UUID         REFERENCES lots (id),
    message         VARCHAR(500) NOT NULL,
    severity        VARCHAR(20)  NOT NULL DEFAULT 'WARNING',
    acknowledged    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_alerts_created_at ON compliance_alerts (created_at DESC);
