-- HomeHub MySQL / MariaDB Migration V2: Utility Meter Readings & Preventive Maintenance

CREATE INDEX idx_utility_period_type ON utility_meter_readings (billing_year, billing_month, utility_type);
CREATE INDEX idx_maint_sched_due_active ON maintenance_schedules (active, next_due_date);
CREATE INDEX idx_maint_logs_asset_time ON maintenance_logs (asset_id, performed_at);
