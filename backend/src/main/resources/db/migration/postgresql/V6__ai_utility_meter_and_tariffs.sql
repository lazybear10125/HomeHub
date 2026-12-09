-- HomeHub PostgreSQL Migration V6: AI Utility Meter Vision, Tariffs & Billing Periods

CREATE TABLE IF NOT EXISTS utility_billing_periods (
    id BIGSERIAL PRIMARY KEY,
    utility_type VARCHAR(20) NOT NULL,
    billing_month INTEGER NOT NULL,
    billing_year INTEGER NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reminder_at TIMESTAMP,
    lock_at TIMESTAMP,
    assigned_user_id BIGINT REFERENCES users(id),
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    total_apartments INTEGER NOT NULL DEFAULT 0,
    auto_generated BOOLEAN NOT NULL DEFAULT false,
    reminder_sent BOOLEAN NOT NULL DEFAULT false,
    note VARCHAR(500),
    created_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_utility_periods_type_ym UNIQUE (utility_type, billing_year, billing_month)
);
CREATE INDEX IF NOT EXISTS idx_utility_periods_status_ym ON utility_billing_periods (status, billing_year, billing_month);

CREATE TABLE IF NOT EXISTS utility_tariffs (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    utility_type VARCHAR(20) NOT NULL,
    pricing_method VARCHAR(20) NOT NULL,
    fixed_unit_price NUMERIC(15, 2),
    vat_percent NUMERIC(5, 2) NOT NULL DEFAULT 0,
    surcharge_percent NUMERIC(5, 2) NOT NULL DEFAULT 0,
    surcharge_fixed NUMERIC(15, 2) NOT NULL DEFAULT 0,
    effective_from DATE NOT NULL,
    effective_to DATE,
    active BOOLEAN NOT NULL DEFAULT true,
    description VARCHAR(500),
    created_by_user_id BIGINT REFERENCES users(id),
    updated_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_utility_tariffs_type_active_eff ON utility_tariffs (utility_type, active, effective_from);

CREATE TABLE IF NOT EXISTS utility_tariff_tiers (
    id BIGSERIAL PRIMARY KEY,
    tariff_id BIGINT NOT NULL REFERENCES utility_tariffs(id) ON DELETE CASCADE,
    tier_order INTEGER NOT NULL,
    label VARCHAR(80),
    min_units NUMERIC(12, 2) NOT NULL,
    max_units NUMERIC(12, 2),
    unit_price NUMERIC(15, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS utility_tariff_histories (
    id BIGSERIAL PRIMARY KEY,
    tariff_id BIGINT NOT NULL,
    tariff_code VARCHAR(50) NOT NULL,
    action VARCHAR(30) NOT NULL,
    snapshot_json TEXT NOT NULL,
    changed_by_user_id BIGINT REFERENCES users(id),
    changed_by_name VARCHAR(120),
    note VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_utility_tariff_hist_tariff ON utility_tariff_histories (tariff_id, created_at);

ALTER TABLE utility_meter_readings ALTER COLUMN current_index DROP NOT NULL;
ALTER TABLE utility_meter_readings ALTER COLUMN recorded_at DROP NOT NULL;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS period_id BIGINT REFERENCES utility_billing_periods(id);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED';
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS meter_image_url VARCHAR(500);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_detected_index NUMERIC(12, 2);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_detected_utility_type VARCHAR(20);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_confidence NUMERIC(5, 4);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_model VARCHAR(80);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_method VARCHAR(50);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_detected_at TIMESTAMP;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_image_quality VARCHAR(40);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS ai_raw_note VARCHAR(500);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS anomaly_flag BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS anomaly_reason VARCHAR(300);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS confirmed_by_user_id BIGINT REFERENCES users(id);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS confirmed_at TIMESTAMP;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS assigned_technician_id BIGINT REFERENCES users(id);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS tariff_id BIGINT;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS tariff_code_snapshot VARCHAR(50);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS tariff_breakdown_json TEXT;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS calculated_subtotal NUMERIC(15, 2);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS calculated_vat_amount NUMERIC(15, 2);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS calculated_surcharge_amount NUMERIC(15, 2);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS calculated_total_amount NUMERIC(15, 2);
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS billed_invoice_id BIGINT;
ALTER TABLE utility_meter_readings ADD COLUMN IF NOT EXISTS billed_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS idx_utility_status_period ON utility_meter_readings (status, billing_year, billing_month);

ALTER TABLE invoice_items ADD COLUMN IF NOT EXISTS calculation_detail_json TEXT;
