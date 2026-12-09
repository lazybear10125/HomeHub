-- HomeHub PostgreSQL Migration V4: Apartment Contracts & Google Sheets Two-Way Sync

CREATE TABLE IF NOT EXISTS apartment_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_code VARCHAR(50) NOT NULL UNIQUE,
    contract_type VARCHAR(20) NOT NULL,
    apartment_id BIGINT NOT NULL REFERENCES apartments(id),
    signer_resident_id BIGINT REFERENCES residents(id),
    signer_name VARCHAR(120) NOT NULL,
    signer_phone VARCHAR(20),
    signer_email VARCHAR(120),
    signer_id_card VARCHAR(30),
    signer_role VARCHAR(30) NOT NULL,
    signed_date DATE,
    start_date DATE NOT NULL,
    end_date DATE,
    contract_value NUMERIC(18, 2),
    status VARCHAR(25) NOT NULL DEFAULT 'DRAFT',
    also_residing BOOLEAN NOT NULL DEFAULT true,
    ownership_percentage NUMERIC(5, 2),
    document_stored_path VARCHAR(500),
    document_file_name VARCHAR(255),
    document_content_type VARCHAR(100),
    document_file_size BIGINT DEFAULT 0,
    residency_request_id BIGINT REFERENCES residency_requests(id),
    linked_owner_id BIGINT REFERENCES apartment_owners(id),
    linked_residency_id BIGINT REFERENCES apartment_residents(id),
    rejection_reason VARCHAR(500),
    termination_reason VARCHAR(500),
    note VARCHAR(1000),
    last_expiry_alert_days INTEGER,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    verified_by_user_id BIGINT REFERENCES users(id),
    verified_at TIMESTAMP,
    terminated_by_user_id BIGINT REFERENCES users(id),
    terminated_at TIMESTAMP,
    deleted_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    sync_source VARCHAR(30) NOT NULL DEFAULT 'HOMEHUB',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_contracts_apartment_status ON apartment_contracts (apartment_id, status);
CREATE INDEX IF NOT EXISTS idx_contracts_type_end ON apartment_contracts (contract_type, status, end_date);
CREATE INDEX IF NOT EXISTS idx_contracts_signer_res ON apartment_contracts (signer_resident_id);

CREATE TABLE IF NOT EXISTS contract_histories (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES apartment_contracts(id),
    action VARCHAR(50) NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30),
    reason VARCHAR(500),
    detail VARCHAR(1000),
    actor_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_contract_hist_contract ON contract_histories (contract_id, created_at DESC);

CREATE TABLE IF NOT EXISTS google_sheets_config (
    id BIGSERIAL PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT false,
    paused BOOLEAN NOT NULL DEFAULT false,
    spreadsheet_id VARCHAR(180),
    spreadsheet_name VARCHAR(200) DEFAULT 'HOMEHUB - BUILDING MANAGEMENT',
    sync_mode VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    sync_interval_seconds INTEGER NOT NULL DEFAULT 300,
    enabled_modules VARCHAR(1000),
    last_sync_at TIMESTAMP,
    last_cursor VARCHAR(120),
    updated_by_user_id BIGINT REFERENCES users(id),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS google_sheets_entity_mappings (
    id BIGSERIAL PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    stable_key VARCHAR(80) NOT NULL UNIQUE,
    sheet_name VARCHAR(80) NOT NULL,
    last_synced_version BIGINT DEFAULT 0,
    last_remote_hash VARCHAR(128),
    last_synced_at TIMESTAMP,
    last_sync_source VARCHAR(30) DEFAULT 'HOMEHUB',
    CONSTRAINT uk_gs_mapping_mod_entity UNIQUE (module_name, entity_id)
);

CREATE TABLE IF NOT EXISTS google_sheets_sync_queue (
    id BIGSERIAL PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL DEFAULT 'UPSERT',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP,
    last_error VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_gs_queue_status_retry ON google_sheets_sync_queue (status, next_retry_at, created_at);

CREATE TABLE IF NOT EXISTS google_sheets_sync_logs (
    id BIGSERIAL PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    sheet_name VARCHAR(80),
    direction VARCHAR(30) NOT NULL,
    sync_mode VARCHAR(20) NOT NULL,
    success_count INTEGER NOT NULL DEFAULT 0,
    failed_count INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL,
    error_message VARCHAR(1000),
    actor_user_id BIGINT REFERENCES users(id),
    actor_username VARCHAR(80),
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_gs_logs_time ON google_sheets_sync_logs (started_at DESC);

CREATE TABLE IF NOT EXISTS google_sheets_conflicts (
    id BIGSERIAL PRIMARY KEY,
    module_name VARCHAR(40) NOT NULL,
    entity_id BIGINT NOT NULL,
    stable_key VARCHAR(80) NOT NULL,
    sheet_name VARCHAR(80) NOT NULL,
    local_snapshot_json TEXT,
    remote_snapshot_json TEXT,
    local_version BIGINT,
    remote_version BIGINT,
    status VARCHAR(35) NOT NULL DEFAULT 'OPEN',
    resolved_by_user_id BIGINT REFERENCES users(id),
    resolved_at TIMESTAMP,
    resolution_note VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_gs_conflicts_status ON google_sheets_conflicts (status, created_at DESC);
