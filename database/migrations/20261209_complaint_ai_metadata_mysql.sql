-- ============================================================================
-- Migration: Add optional AI assistant metadata & idempotency key to complaints
-- Target: MySQL 8.0 / MariaDB
-- Safe for existing rows: all columns are NULLABLE.
-- ============================================================================

USE buildingcare;

SET @col_ai_summary := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'complaints' AND COLUMN_NAME = 'ai_summary'
);
SET @sql_ai_summary := IF(
    @col_ai_summary = 0,
    'ALTER TABLE complaints ADD COLUMN ai_summary VARCHAR(500) NULL AFTER resolution_summary',
    'SELECT 1'
);
PREPARE s1 FROM @sql_ai_summary; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @col_ai_prio := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'complaints' AND COLUMN_NAME = 'ai_suggested_priority'
);
SET @sql_ai_prio := IF(
    @col_ai_prio = 0,
    'ALTER TABLE complaints ADD COLUMN ai_suggested_priority VARCHAR(20) NULL AFTER ai_summary',
    'SELECT 1'
);
PREPARE s2 FROM @sql_ai_prio; EXECUTE s2; DEALLOCATE PREPARE s2;

SET @col_ai_cat := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'complaints' AND COLUMN_NAME = 'ai_suggested_category_code'
);
SET @sql_ai_cat := IF(
    @col_ai_cat = 0,
    'ALTER TABLE complaints ADD COLUMN ai_suggested_category_code VARCHAR(40) NULL AFTER ai_suggested_priority',
    'SELECT 1'
);
PREPARE s3 FROM @sql_ai_cat; EXECUTE s3; DEALLOCATE PREPARE s3;

SET @col_client_req := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'complaints' AND COLUMN_NAME = 'client_request_id'
);
SET @sql_client_req := IF(
    @col_client_req = 0,
    'ALTER TABLE complaints ADD COLUMN client_request_id VARCHAR(64) NULL AFTER ai_suggested_category_code',
    'SELECT 1'
);
PREPARE s4 FROM @sql_client_req; EXECUTE s4; DEALLOCATE PREPARE s4;

SET @idx_client_req := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'complaints' AND INDEX_NAME = 'uk_complaints_resident_client_req'
);
SET @sql_idx_client_req := IF(
    @idx_client_req = 0,
    'ALTER TABLE complaints ADD CONSTRAINT uk_complaints_resident_client_req UNIQUE (resident_id, client_request_id)',
    'SELECT 1'
);
PREPARE s5 FROM @sql_idx_client_req; EXECUTE s5; DEALLOCATE PREPARE s5;
