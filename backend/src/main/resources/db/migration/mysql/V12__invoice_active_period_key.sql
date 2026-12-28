-- V12: Allow multiple cancelled historical invoices per period while enforcing one active invoice via active_period_key
ALTER TABLE invoices
    DROP INDEX uk_invoices_apartment_period;

ALTER TABLE invoices
    ADD COLUMN active_period_key VARCHAR(64) NULL;

UPDATE invoices
SET active_period_key = CASE
    WHEN status = 'CANCELLED' THEN NULL
    ELSE CONCAT(apartment_id, ':', billing_year, ':', billing_month)
END;

ALTER TABLE invoices
    ADD CONSTRAINT uk_invoices_active_period UNIQUE (active_period_key);
