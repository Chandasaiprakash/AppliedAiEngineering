CREATE TABLE IF NOT EXISTS ingestion_job (
    id uuid PRIMARY KEY,
    tenant text NOT NULL,
    department text NOT NULL,
    requested_by text NOT NULL,
    document_id text NOT NULL,
    filename text NOT NULL,
    pdf bytea,
    state text NOT NULL CHECK (state IN ('PENDING','PROCESSING','RETRYING','FAILED','COMPLETED')),
    attempts int NOT NULL DEFAULT 0,
    chunks int NOT NULL DEFAULT 0,
    worker uuid,
    event_id uuid NOT NULL,
    lease_until timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS ingestion_live_document
    ON ingestion_job(tenant,department,document_id) WHERE state <> 'FAILED';
CREATE TABLE IF NOT EXISTS ingestion_outbox (
    id uuid PRIMARY KEY,
    job_id uuid NOT NULL REFERENCES ingestion_job(id),
    topic text NOT NULL,
    available_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz
);
CREATE INDEX IF NOT EXISTS ingestion_due ON ingestion_outbox(available_at) WHERE sent_at IS NULL;
