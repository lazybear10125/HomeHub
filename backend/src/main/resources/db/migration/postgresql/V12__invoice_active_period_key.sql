-- V12: Allow multiple cancelled historical invoices per period while enforcing one active invoice via active_period_key
ALTER TABLE invoices
    DROP CONSTRAINT IF EXISTS uk_invoices_apartment_period;

ALTER TABLE invoices
    ADD COLUMN IF NOT EXISTS active_period_key VARCHAR(64);

UPDATE invoices
SET active_period_key = CASE
    WHEN status = 'CANCELLED' THEN NULL
    ELSE apartment_id || ':' || billing_year || ':' || billing_month
END
WHERE active_period_key IS NULL AND status <> 'CANCELLED';

ALTER TABLE invoices
    ADD CONSTRAINT uk_invoices_active_period UNIQUE (active_period_key);
