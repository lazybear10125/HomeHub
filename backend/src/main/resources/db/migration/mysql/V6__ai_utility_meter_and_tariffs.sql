-- HomeHub MySQL/MariaDB Migration V6: AI Utility Meter Vision, Tariffs & Billing Periods

CREATE TABLE IF NOT EXISTS utility_billing_periods (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    utility_type VARCHAR(20) NOT NULL,
    billing_month INT NOT NULL,
    billing_year INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reminder_at DATETIME NULL,
    lock_at DATETIME NULL,
    assigned_user_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    total_apartments INT NOT NULL DEFAULT 0,
    auto_generated BOOLEAN NOT NULL DEFAULT FALSE,
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(500) NULL,
    created_by_user_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_utility_periods_type_ym (utility_type, billing_year, billing_month),
    INDEX idx_utility_periods_status_ym (status, billing_year, billing_month)
);

CREATE TABLE IF NOT EXISTS utility_tariffs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    utility_type VARCHAR(20) NOT NULL,
    pricing_method VARCHAR(20) NOT NULL,
    fixed_unit_price DECIMAL(15, 2) NULL,
    vat_percent DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    surcharge_percent DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    surcharge_fixed DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500) NULL,
    created_by_user_id BIGINT NULL,
    updated_by_user_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_utility_tariffs_type_active_eff (utility_type, active, effective_from)
);

CREATE TABLE IF NOT EXISTS utility_tariff_tiers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tariff_id BIGINT NOT NULL,
    tier_order INT NOT NULL,
    label VARCHAR(80) NULL,
    min_units DECIMAL(12, 2) NOT NULL,
    max_units DECIMAL(12, 2) NULL,
    unit_price DECIMAL(15, 2) NOT NULL,
    CONSTRAINT fk_utility_tiers_tariff FOREIGN KEY (tariff_id) REFERENCES utility_tariffs(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS utility_tariff_histories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tariff_id BIGINT NOT NULL,
    tariff_code VARCHAR(50) NOT NULL,
    action VARCHAR(30) NOT NULL,
    snapshot_json TEXT NOT NULL,
    changed_by_user_id BIGINT NULL,
    changed_by_name VARCHAR(120) NULL,
    note VARCHAR(300) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_utility_tariff_hist_tariff (tariff_id, created_at)
);

ALTER TABLE utility_meter_readings
    MODIFY COLUMN current_index DECIMAL(12, 2) NULL,
    MODIFY COLUMN recorded_at DATETIME NULL;
