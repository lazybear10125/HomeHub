-- V13: Add optimistic locking version and active_tx_reference so rejected payment references can be reused
ALTER TABLE payments
    DROP CONSTRAINT IF EXISTS uk_payments_tx_ref;

ALTER TABLE payments
    DROP CONSTRAINT IF EXISTS payments_transaction_reference_key;

ALTER TABLE payments
    ADD COLUMN IF NOT EXISTS active_tx_reference VARCHAR(100);

ALTER TABLE payments
    ADD COLUMN IF NOT EXISTS version BIGINT;

UPDATE payments
SET active_tx_reference = CASE
    WHEN status = 'REJECTED' OR transaction_reference IS NULL OR TRIM(transaction_reference) = '' THEN NULL
    ELSE UPPER(TRIM(transaction_reference))
END
WHERE active_tx_reference IS NULL AND status <> 'REJECTED';

ALTER TABLE payments
    ADD CONSTRAINT uk_payments_active_tx_ref UNIQUE (active_tx_reference);
