-- V13: Add optimistic locking version and active_tx_reference so rejected payment references can be reused
ALTER TABLE payments
    DROP INDEX uk_payments_tx_ref;

ALTER TABLE payments
    ADD COLUMN active_tx_reference VARCHAR(100) NULL,
    ADD COLUMN version BIGINT NULL;

UPDATE payments
SET active_tx_reference = CASE
    WHEN status = 'REJECTED' OR transaction_reference IS NULL OR TRIM(transaction_reference) = '' THEN NULL
    ELSE UPPER(TRIM(transaction_reference))
END;

ALTER TABLE payments
    ADD CONSTRAINT uk_payments_active_tx_ref UNIQUE (active_tx_reference);
