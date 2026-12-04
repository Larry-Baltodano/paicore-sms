-- CDR (Call Detail Record) table.
-- One row per SMS submission.
-- The API only exposes SUBMITTED and FAILED; PENDING is an internal
-- technical state used to guarantee every accepted request has a CDR.

CREATE TABLE cdr (
                     cdr_id              UUID PRIMARY KEY,
                     message_id          UUID NOT NULL UNIQUE,
                     smpp_message_id     VARCHAR(255),
                     source_address      VARCHAR(20) NOT NULL,
                     destination_address VARCHAR(20) NOT NULL,
                     message_text        VARCHAR(160) NOT NULL,
                     status              VARCHAR(20) NOT NULL,
                     command_status      INTEGER,
                     error_message       VARCHAR(500),
                     started_at          TIMESTAMPTZ NOT NULL,
                     completed_at        TIMESTAMPTZ,
                     processing_time_ms  BIGINT,
                     CONSTRAINT chk_cdr_status CHECK (status IN ('PENDING', 'SUBMITTED', 'FAILED'))
);

-- Index for the typical CDR query: date range + optional filters.
CREATE INDEX idx_cdr_started_at ON cdr (started_at DESC);
CREATE INDEX idx_cdr_status ON cdr (status);
CREATE INDEX idx_cdr_message_id ON cdr (message_id);