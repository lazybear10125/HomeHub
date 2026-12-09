-- HomeHub PostgreSQL Schema Hardening & Partial Unique Constraints (V1)
-- Safe & idempotent: never deletes or modifies user business rows.

ALTER TABLE apartments DROP CONSTRAINT IF EXISTS uk_apartments_building_floor_num;
ALTER TABLE apartments DROP CONSTRAINT IF EXISTS apartments_apartment_code_key;

DROP INDEX IF EXISTS uk_apartments_building_floor_num;
DROP INDEX IF EXISTS apartments_apartment_code_key;

-- Active-only uniqueness so soft-deleted apartments (deleted_at IS NOT NULL) can be cleanly recreated
CREATE UNIQUE INDEX IF NOT EXISTS uk_apartments_code_active
    ON apartments (apartment_code)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_apartments_slot_active
    ON apartments (building_id, floor_number, apartment_number)
    WHERE deleted_at IS NULL;

-- Only one active assignment per complaint at a time
CREATE UNIQUE INDEX IF NOT EXISTS uk_complaint_assignments_current
    ON complaint_assignments (complaint_id)
    WHERE is_current = true;

-- Only one ACTIVE vehicle per normalized license plate
CREATE UNIQUE INDEX IF NOT EXISTS uk_vehicles_plate_active
    ON vehicles (UPPER(license_plate))
    WHERE status = 'ACTIVE';

-- Core query performance indexes
CREATE INDEX IF NOT EXISTS idx_invoices_status_due ON invoices (status, due_date);
CREATE INDEX IF NOT EXISTS idx_invoices_period ON invoices (billing_year, billing_month);
CREATE INDEX IF NOT EXISTS idx_payments_invoice_status ON payments (invoice_id, status);
CREATE INDEX IF NOT EXISTS idx_payments_apartment_paid ON payments (apartment_id, paid_at DESC);
CREATE INDEX IF NOT EXISTS idx_complaints_status_priority ON complaints (status, priority);
CREATE INDEX IF NOT EXISTS idx_complaints_apartment_created ON complaints (apartment_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_read_created ON notifications (user_id, is_read, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_activity_logs_created ON activity_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_activity_logs_entity ON activity_logs (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_residency_requests_status_submitted ON residency_requests (status, submitted_at DESC);
CREATE INDEX IF NOT EXISTS idx_residency_requests_apt_status ON residency_requests (apartment_id, status);
