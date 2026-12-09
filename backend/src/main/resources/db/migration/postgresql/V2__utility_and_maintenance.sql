-- HomeHub PostgreSQL Migration V2: Utility Meter Readings & Preventive Maintenance

CREATE TABLE IF NOT EXISTS utility_meter_readings (
    id BIGSERIAL PRIMARY KEY,
    apartment_id BIGINT NOT NULL REFERENCES apartments(id),
    utility_type VARCHAR(20) NOT NULL,
    billing_month INTEGER NOT NULL,
    billing_year INTEGER NOT NULL,
    previous_index NUMERIC(12, 2) NOT NULL,
    current_index NUMERIC(12, 2) NOT NULL,
    consumption NUMERIC(12, 2) NOT NULL,
    note VARCHAR(255),
    recorded_by_user_id BIGINT REFERENCES users(id),
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_utility_readings_apt_type_period UNIQUE (apartment_id, utility_type, billing_year, billing_month)
);
CREATE INDEX IF NOT EXISTS idx_utility_period_type ON utility_meter_readings (billing_year, billing_month, utility_type);

CREATE TABLE IF NOT EXISTS building_assets (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(40) NOT NULL,
    building_id BIGINT REFERENCES buildings(id),
    location VARCHAR(200),
    serial_number VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    installed_date DATE,
    note VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS maintenance_schedules (
    id BIGSERIAL PRIMARY KEY,
    asset_id BIGINT NOT NULL REFERENCES building_assets(id),
    title VARCHAR(180) NOT NULL,
    description VARCHAR(500),
    frequency_days INTEGER NOT NULL,
    next_due_date DATE NOT NULL,
    assigned_technician_id BIGINT REFERENCES users(id),
    active BOOLEAN NOT NULL DEFAULT true,
    last_completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_maint_sched_due_active ON maintenance_schedules (active, next_due_date);

CREATE TABLE IF NOT EXISTS maintenance_logs (
    id BIGSERIAL PRIMARY KEY,
    asset_id BIGINT NOT NULL REFERENCES building_assets(id),
    schedule_id BIGINT REFERENCES maintenance_schedules(id),
    performed_by_user_id BIGINT NOT NULL REFERENCES users(id),
    performed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    result VARCHAR(30) NOT NULL,
    cost NUMERIC(15, 2) NOT NULL DEFAULT 0,
    summary VARCHAR(1000) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_maint_logs_asset_time ON maintenance_logs (asset_id, performed_at DESC);
