-- V15: Backfill NULL optimistic-locking version columns to 0
UPDATE payments SET version = 0 WHERE version IS NULL;
UPDATE residency_requests SET version = 0 WHERE version IS NULL;
UPDATE inspection_requests SET version = 0 WHERE version IS NULL;
UPDATE finance_notifications SET version = 0 WHERE version IS NULL;
UPDATE acceptance_records SET version = 0 WHERE version IS NULL;

ALTER TABLE payments ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE residency_requests ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE inspection_requests ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE finance_notifications ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE acceptance_records ALTER COLUMN version SET DEFAULT 0;
