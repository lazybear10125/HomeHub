-- ============================================================================
-- Migration: Buildings, Structured Apartment Codes, Ownership Percentage,
--            NEED_MORE_INFO, Offline Intake & Full Status Transition Logs
-- Target: MySQL 8.0 / MariaDB
-- ============================================================================

USE buildingcare;

-- 1. Create buildings table & seed default Building A if empty
CREATE TABLE IF NOT EXISTS buildings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    address VARCHAR(255) NULL,
    description VARCHAR(255) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_buildings_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO buildings (code, name, description, status)
VALUES ('A', 'Tòa A', 'Tòa nhà mặc định', 'ACTIVE');

-- 2. Add building_id to floors and replace global uk_floors_number with (building_id, floor_number)
SET @col_fl_bld := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'floors' AND COLUMN_NAME = 'building_id');
SET @sql_fl_bld := IF(@col_fl_bld = 0, 'ALTER TABLE floors ADD COLUMN building_id BIGINT NULL AFTER id', 'SELECT 1');
PREPARE s1 FROM @sql_fl_bld; EXECUTE s1; DEALLOCATE PREPARE s1;

UPDATE floors f
JOIN buildings b ON b.code = 'A'
SET f.building_id = b.id
WHERE f.building_id IS NULL;

-- 3. Add building_id, floor_number, apartment_number to apartments and backfill legacy rows safely
SET @col_apt_bld := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apartments' AND COLUMN_NAME = 'building_id');
SET @sql_apt_bld := IF(@col_apt_bld = 0, 'ALTER TABLE apartments ADD COLUMN building_id BIGINT NULL AFTER id', 'SELECT 1');
PREPARE s2 FROM @sql_apt_bld; EXECUTE s2; DEALLOCATE PREPARE s2;

SET @col_apt_fl := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apartments' AND COLUMN_NAME = 'floor_number');
SET @sql_apt_fl := IF(@col_apt_fl = 0, 'ALTER TABLE apartments ADD COLUMN floor_number INT NULL AFTER floor_id', 'SELECT 1');
PREPARE s3 FROM @sql_apt_fl; EXECUTE s3; DEALLOCATE PREPARE s3;

SET @col_apt_num := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apartments' AND COLUMN_NAME = 'apartment_number');
SET @sql_apt_num := IF(@col_apt_num = 0, 'ALTER TABLE apartments ADD COLUMN apartment_number VARCHAR(10) NULL AFTER floor_number', 'SELECT 1');
PREPARE s4 FROM @sql_apt_num; EXECUTE s4; DEALLOCATE PREPARE s4;

UPDATE apartments a
JOIN floors f ON f.id = a.floor_id
JOIN buildings b ON b.code = 'A'
SET a.building_id = COALESCE(a.building_id, f.building_id, b.id),
    a.floor_number = COALESCE(a.floor_number, f.floor_number),
    a.apartment_number = COALESCE(
        NULLIF(TRIM(a.apartment_number), ''),
        LPAD(RIGHT(REGEXP_REPLACE(COALESCE(a.apartment_code, ''), '[^0-9]', ''), 2), 2, '0'),
        LPAD(a.id, 2, '0')
    )
WHERE a.building_id IS NULL OR a.floor_number IS NULL OR a.apartment_number IS NULL;

UPDATE apartments a
JOIN buildings b ON b.id = a.building_id
SET a.apartment_code = CONCAT(b.code, LPAD(a.floor_number, 2, '0'), LPAD(a.apartment_number, 2, '0'))
WHERE a.apartment_code IS NULL OR TRIM(a.apartment_code) = '';

ALTER TABLE apartments
    MODIFY COLUMN building_id BIGINT NOT NULL,
    MODIFY COLUMN floor_number INT NOT NULL,
    MODIFY COLUMN apartment_number VARCHAR(10) NOT NULL,
    MODIFY COLUMN apartment_code VARCHAR(30) NOT NULL;

-- 4. Add ownership_percentage, offline intake, sponsor_name, and log status transitions
SET @col_own_pct := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apartment_owners' AND COLUMN_NAME = 'ownership_percentage');
SET @sql_own_pct := IF(@col_own_pct = 0, 'ALTER TABLE apartment_owners ADD COLUMN ownership_percentage DECIMAL(5,2) NOT NULL DEFAULT 100.00 AFTER ownership_type', 'SELECT 1');
PREPARE s5 FROM @sql_own_pct; EXECUTE s5; DEALLOCATE PREPARE s5;

SET @col_req_ch := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_requests' AND COLUMN_NAME = 'channel');
SET @sql_req_ch := IF(@col_req_ch = 0, 'ALTER TABLE residency_requests ADD COLUMN channel VARCHAR(20) NOT NULL DEFAULT ''ONLINE'' AFTER status', 'SELECT 1');
PREPARE s6 FROM @sql_req_ch; EXECUTE s6; DEALLOCATE PREPARE s6;

SET @col_req_cb := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_requests' AND COLUMN_NAME = 'created_by');
SET @sql_req_cb := IF(@col_req_cb = 0, 'ALTER TABLE residency_requests ADD COLUMN created_by BIGINT NULL AFTER channel', 'SELECT 1');
PREPARE s7 FROM @sql_req_cb; EXECUTE s7; DEALLOCATE PREPARE s7;

SET @col_req_pct := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_requests' AND COLUMN_NAME = 'ownership_percentage');
SET @sql_req_pct := IF(@col_req_pct = 0, 'ALTER TABLE residency_requests ADD COLUMN ownership_percentage DECIMAL(5,2) NULL AFTER ownership_type', 'SELECT 1');
PREPARE s8 FROM @sql_req_pct; EXECUTE s8; DEALLOCATE PREPARE s8;

SET @col_req_sp := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_requests' AND COLUMN_NAME = 'sponsor_name');
SET @sql_req_sp := IF(@col_req_sp = 0, 'ALTER TABLE residency_requests ADD COLUMN sponsor_name VARCHAR(120) NULL AFTER landlord_phone', 'SELECT 1');
PREPARE s9 FROM @sql_req_sp; EXECUTE s9; DEALLOCATE PREPARE s9;

SET @col_log_fs := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_relationship_logs' AND COLUMN_NAME = 'from_status');
SET @sql_log_fs := IF(@col_log_fs = 0, 'ALTER TABLE residency_relationship_logs ADD COLUMN from_status VARCHAR(30) NULL AFTER action', 'SELECT 1');
PREPARE s10 FROM @sql_log_fs; EXECUTE s10; DEALLOCATE PREPARE s10;

SET @col_log_ts := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_relationship_logs' AND COLUMN_NAME = 'to_status');
SET @sql_log_ts := IF(@col_log_ts = 0, 'ALTER TABLE residency_relationship_logs ADD COLUMN to_status VARCHAR(30) NULL AFTER from_status', 'SELECT 1');
PREPARE s11 FROM @sql_log_ts; EXECUTE s11; DEALLOCATE PREPARE s11;

SET @col_log_rs := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'residency_relationship_logs' AND COLUMN_NAME = 'reason');
SET @sql_log_rs := IF(@col_log_rs = 0, 'ALTER TABLE residency_relationship_logs ADD COLUMN reason VARCHAR(500) NULL AFTER to_status', 'SELECT 1');
PREPARE s12 FROM @sql_log_rs; EXECUTE s12; DEALLOCATE PREPARE s12;

-- 5. Replace global floors unique index with (building_id, floor_number) & add apartment location unique constraint
SET @idx_fl_old := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'floors' AND INDEX_NAME = 'uk_floors_number');
SET @sql_fl_drop := IF(@idx_fl_old > 0, 'ALTER TABLE floors DROP INDEX uk_floors_number', 'SELECT 1');
PREPARE s13 FROM @sql_fl_drop; EXECUTE s13; DEALLOCATE PREPARE s13;

SET @idx_fl_new := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'floors' AND INDEX_NAME = 'uk_floors_building_number');
SET @sql_fl_new := IF(@idx_fl_new = 0, 'ALTER TABLE floors ADD CONSTRAINT uk_floors_building_number UNIQUE (building_id, floor_number)', 'SELECT 1');
PREPARE s14 FROM @sql_fl_new; EXECUTE s14; DEALLOCATE PREPARE s14;

SET @idx_apt_loc := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apartments' AND INDEX_NAME = 'uk_apartments_building_floor_num');
SET @sql_apt_loc := IF(@idx_apt_loc = 0, 'ALTER TABLE apartments ADD CONSTRAINT uk_apartments_building_floor_num UNIQUE (building_id, floor_number, apartment_number)', 'SELECT 1');
PREPARE s15 FROM @sql_apt_loc; EXECUTE s15; DEALLOCATE PREPARE s15;

SET @fk_fl_b := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'floors' AND CONSTRAINT_NAME = 'fk_floors_building');
SET @sql_fk_fl := IF(@fk_fl_b = 0, 'ALTER TABLE floors ADD CONSTRAINT fk_floors_building FOREIGN KEY (building_id) REFERENCES buildings(id)', 'SELECT 1');
PREPARE s16 FROM @sql_fk_fl; EXECUTE s16; DEALLOCATE PREPARE s16;

SET @fk_apt_b := (SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE() AND TABLE_NAME = 'apartments' AND CONSTRAINT_NAME = 'fk_apartments_building');
SET @sql_fk_apt := IF(@fk_apt_b = 0, 'ALTER TABLE apartments ADD CONSTRAINT fk_apartments_building FOREIGN KEY (building_id) REFERENCES buildings(id)', 'SELECT 1');
PREPARE s17 FROM @sql_fk_apt; EXECUTE s17; DEALLOCATE PREPARE s17;

INSERT IGNORE INTO buildings (code, name, description, status)
VALUES ('B', 'Tòa B', 'Tòa căn hộ B', 'ACTIVE');
