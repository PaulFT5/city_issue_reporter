CREATE TABLE report (
    id             BIGSERIAL PRIMARY KEY,
    issue_type     VARCHAR(30)      NOT NULL,
    description    VARCHAR(1000)    NOT NULL,
    lat            DOUBLE PRECISION NOT NULL,
    lon            DOUBLE PRECISION NOT NULL,
    photo_path     VARCHAR(255),
    severity       VARCHAR(10)      NOT NULL,
    status         VARCHAR(10)      NOT NULL,
    crew           VARCHAR(20),
    priority       INTEGER,
    merged_into_id BIGINT REFERENCES report (id),
    created_at     TIMESTAMPTZ      NOT NULL
);
CREATE INDEX idx_report_created_at ON report (created_at);
CREATE INDEX idx_report_status ON report (status);

CREATE TABLE proposal (
    id         BIGSERIAL PRIMARY KEY,
    kind       VARCHAR(10)   NOT NULL,
    crew       VARCHAR(20),
    priority   INTEGER,
    reason     VARCHAR(1000) NOT NULL,
    status     VARCHAR(10)   NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL,
    decided_at TIMESTAMPTZ
);
CREATE INDEX idx_proposal_status ON proposal (status);

-- MERGE: the first report (position 0) is kept, the others are merged into it.
-- DISPATCH: exactly one report.
CREATE TABLE proposal_report (
    proposal_id BIGINT  NOT NULL REFERENCES proposal (id),
    position    INTEGER NOT NULL,
    report_id   BIGINT  NOT NULL REFERENCES report (id),
    PRIMARY KEY (proposal_id, position)
);
