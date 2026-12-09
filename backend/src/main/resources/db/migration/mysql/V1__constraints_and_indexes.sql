-- HomeHub MySQL / MariaDB Reference Indexes (V1)
-- Active-record uniqueness for soft-deleted apartments is also guarded transactionally in BuildingService.

CREATE INDEX idx_invoices_status_due ON invoices (status, due_date);
CREATE INDEX idx_invoices_period ON invoices (billing_year, billing_month);
CREATE INDEX idx_payments_invoice_status ON payments (invoice_id, status);
CREATE INDEX idx_payments_apartment_paid ON payments (apartment_id, paid_at);
CREATE INDEX idx_complaints_status_priority ON complaints (status, priority);
CREATE INDEX idx_complaints_apartment_created ON complaints (apartment_id, created_at);
CREATE INDEX idx_notifications_user_read_created ON notifications (user_id, is_read, created_at);
CREATE INDEX idx_activity_logs_created ON activity_logs (created_at);
CREATE INDEX idx_activity_logs_entity ON activity_logs (entity_type, entity_id);
CREATE INDEX idx_residency_requests_status_submitted ON residency_requests (status, submitted_at);
CREATE INDEX idx_residency_requests_apt_status ON residency_requests (apartment_id, status);
