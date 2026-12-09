-- HomeHub MySQL/MariaDB Migration V4: Apartment Contracts & Google Sheets Two-Way Sync

CREATE TABLE IF NOT EXISTS apartment_contracts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_code VARCHAR(50) NOT NULL UNIQUE,
    contract_type VARCHAR(20) NOT NULL,
    apartment_id BIGINT NOT NULL,
    signer_resident_id BIGINT NULL,
    signer_name VARCHAR(120) NOT NULL,
    signer_phone VARCHAR(20) NULL,
    signer_email VARCHAR(120) NULL,
    signer_id_card VARCHAR(30) NULL,
    signer_role VARCHAR(30) NOT NULL,
    signed_date DATE NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    contract_value DECIMAL(18, 2) NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'DRAFT',
    also_residing BOOLEAN NOT NULL DEFAULT TRUE,
    ownership_percentage DECIMAL(5, 2) NULL,
    document_stored_path VARCHAR(500) NULL,
    document_file_name VARCHAR(255) NULL,
    document_content_type VARCHAR(100) NULL,
    document_file_size BIGINT DEFAULT 0,
    residency_request_id BIGINT NULL,
    linked_owner_id BIGINT NULL,
    linked_residency_id BIGINT NULL,
    rejection_reason VARCHAR(500) NULL,
    termination_reason VARCHAR(500) NULL,
    note VARCHAR(1000) NULL,
    last_expiry_alert_days INT NULL,
    created_by_user_id BIGINT NOT NULL,
    verified_by_user_id BIGINT NULL,
    verified_at DATETIME NULL,
    terminated_by_user_id BIGINT NULL,
    terminated_at DATETIME NULL,
    deleted_at DATETIME NULL,
    version BIGINT NOT NULL DEFAULT 0,
    sync_source VARCHAR(30) NOT NULL DEFAULT 'HOMEHUB',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_contracts_apartment_status (apartment_id, status),
    INDEX idx_contracts_type_end (contract_type, status, end_date),
    INDEX idx_contracts_signer_res (signer_resident_id)
);

CREATE TABLE IF NOT EXISTS contract_histories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NULL,
    reason VARCHAR(500) NULL,
    detail VARCHAR(1000) NULL,
    actor_user_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_contract_hist_contract (contract_id, created_at)
);

CREATE TABLE IF NOT EXISTS google_sheets_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    paused BOOLEAN NOT NULL DEFAULT FALSE,
    spreadsheet_id VARCHAR(180) NULL,
    spreadsheet_name VARCHAR(200) DEFAULT 'HOMEHUB - BUILDING MANAGEMENT',
    sync_mode VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    sync_interval_seconds INT NOT NULL DEFAULT 300,
    enabled_modules VARCHAR(1000) NULL,
    last_sync_at DATETIME NULL,
    last_cursor VARCHAR(120) NULL,
    updated_by_user_id BIGINT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS google_sheets_entity_mappings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    stable_key VARCHAR(80) NOT NULL UNIQUE,
    sheet_name VARCHAR(80) NOT NULL,
    last_synced_version BIGINT DEFAULT 0,
    last_remote_hash VARCHAR(128) NULL,
    last_synced_at DATETIME NULL,
    last_sync_source VARCHAR(30) DEFAULT 'HOMEHUB',
    UNIQUE KEY uk_gs_mapping_mod_entity (module_name, entity_id)
);

CREATE TABLE IF NOT EXISTS google_sheets_sync_queue (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL DEFAULT 'UPSERT',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    next_retry_at DATETIME NULL,
    last_error VARCHAR(1000) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_gs_queue_status_retry (status, next_retry_at, created_at)
);

CREATE TABLE IF NOT EXISTS google_sheets_sync_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    sheet_name VARCHAR(80) NULL,
    direction VARCHAR(30) NOT NULL,
    sync_mode VARCHAR(20) NOT NULL,
    success_count INT NOT NULL DEFAULT 0,
    failed_count INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL,
    error_message VARCHAR(1000) NULL,
    actor_user_id BIGINT NULL,
    actor_username VARCHAR(80) NULL,
    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME NULL,
    INDEX idx_gs_logs_time (started_at)
);

CREATE TABLE IF NOT EXISTS google_sheets_conflicts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    stable_key VARCHAR(80) NOT NULL,
    sheet_name VARCHAR(80) NOT NULL,
    local_snapshot_json TEXT NULL,
    remote_snapshot_json TEXT NULL,
    local_version BIGINT NULL,
    remote_version BIGINT NULL,
    status VARCHAR(35) NOT NULL DEFAULT 'OPEN',
    resolved_by_user_id BIGINT NULL,
    resolved_at DATETIME NULL,
    resolution_note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_gs_conflicts_status (status, created_at)
);
