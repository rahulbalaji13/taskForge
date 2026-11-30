CREATE TABLE jobs (
    id UUID PRIMARY KEY,
    idempotency_key VARCHAR(255) UNIQUE,
    job_type VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    priority INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    scheduled_at TIMESTAMP WITH TIME ZONE,
    next_run_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    locked_by VARCHAR(120),
    locked_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_jobs_priority CHECK (priority BETWEEN 1 AND 10),
    CONSTRAINT chk_jobs_status CHECK (status IN
        ('PENDING','SCHEDULED','QUEUED','RUNNING','RETRYING','COMPLETED','FAILED','DEAD_LETTER','CANCELLED'))
);
CREATE INDEX idx_jobs_dispatch ON jobs(status, next_run_at, priority DESC, created_at);
CREATE INDEX idx_jobs_created_at ON jobs(created_at DESC);
