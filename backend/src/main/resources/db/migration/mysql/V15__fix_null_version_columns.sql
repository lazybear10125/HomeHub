-- V15: Backfill NULL optimistic-locking version columns to 0
UPDATE payments SET version = 0 WHERE version IS NULL;
UPDATE residency_requests SET version = 0 WHERE version IS NULL;
UPDATE inspection_requests SET version = 0 WHERE version IS NULL;
UPDATE finance_notifications SET version = 0 WHERE version IS NULL;
UPDATE acceptance_records SET version = 0 WHERE version IS NULL;

ALTER TABLE payments MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE residency_requests MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE inspection_requests MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE finance_notifications MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE acceptance_records MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
