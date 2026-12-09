-- ============================================================================
-- Migration: Add optional AI assistant metadata & idempotency key to complaints
-- Target: PostgreSQL (Production / Render)
-- Safe for existing rows: all columns are NULLABLE.
-- ============================================================================

ALTER TABLE complaints
    ADD COLUMN IF NOT EXISTS ai_summary VARCHAR(500) NULL,
    ADD COLUMN IF NOT EXISTS ai_suggested_priority VARCHAR(20) NULL,
    ADD COLUMN IF NOT EXISTS ai_suggested_category_code VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS client_request_id VARCHAR(64) NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_complaints_resident_client_req
    ON complaints (resident_id, client_request_id)
    WHERE client_request_id IS NOT NULL;
