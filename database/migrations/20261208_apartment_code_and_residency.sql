-- ============================================================================
-- Migration: Safe Apartment Code Backfill, Constraints & Residency Tables
-- Target: MySQL 8.0 / MariaDB
-- ============================================================================

USE buildingcare;

-- 1. Backfill any legacy apartments missing apartment_code before enforcing NOT NULL + UNIQUE
UPDATE apartments
SET apartment_code = CONCAT('APT-', id)
WHERE apartment_code IS NULL OR TRIM(apartment_code) = '';

UPDATE apartments
SET apartment_code = UPPER(TRIM(apartment_code))
WHERE apartment_code IS NOT NULL;

ALTER TABLE apartments
    MODIFY COLUMN apartment_code VARCHAR(30) NOT NULL;

-- Ensure UNIQUE constraint exists on apartments.apartment_code
SET @idx_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'apartments'
      AND INDEX_NAME = 'uk_apartments_code'
);
SET @sql_idx := IF(@idx_exists = 0,
    'ALTER TABLE apartments ADD CONSTRAINT uk_apartments_code UNIQUE (apartment_code)',
    'SELECT 1'
);
PREPARE stmt FROM @sql_idx;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. Allow NULL id_card_number on self-registered resident profiles until verified
ALTER TABLE residents
    MODIFY COLUMN id_card_number VARCHAR(30) NULL;

-- 3. Create apartment_owners, residency_requests, residency_documents,
--    resident_invitations, residency_relationship_logs, password_reset_tokens if missing
CREATE TABLE IF NOT EXISTS apartment_owners (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    ownership_type VARCHAR(20) NOT NULL DEFAULT 'SOLE',
    ownership_certificate_no VARCHAR(100) NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    active TINYINT(1) NOT NULL DEFAULT 1,
    source_request_id BIGINT NULL,
    approved_by BIGINT NULL,
    approved_at DATETIME NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_apt_own_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_apt_own_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_apt_own_approved_by FOREIGN KEY (approved_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_apt_own_apartment_active (apartment_id, active),
    INDEX idx_apt_own_resident_active (resident_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS residency_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    request_type VARCHAR(30) NOT NULL,
    relationship_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    active_dedupe_key VARCHAR(120) NULL,
    also_residing TINYINT(1) NOT NULL DEFAULT 0,
    ownership_type VARCHAR(20) NULL,
    ownership_certificate_no VARCHAR(100) NULL,
    landlord_name VARCHAR(120) NULL,
    landlord_phone VARCHAR(20) NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    id_card_number VARCHAR(30) NULL,
    note VARCHAR(500) NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by BIGINT NULL,
    reviewed_at DATETIME NULL,
    rejection_reason VARCHAR(500) NULL,
    resubmitted_count INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_res_req_active_dedupe UNIQUE (active_dedupe_key),
    CONSTRAINT fk_res_req_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_req_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_req_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_res_req_status (status),
    INDEX idx_res_req_resident (resident_id),
    INDEX idx_res_req_apartment (apartment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS residency_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    document_type VARCHAR(40) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    stored_path VARCHAR(500) NOT NULL,
    content_type VARCHAR(100) NULL,
    file_size BIGINT NOT NULL DEFAULT 0,
    uploaded_by BIGINT NOT NULL,
    uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    verified_by BIGINT NULL,
    verified_at DATETIME NULL,
    rejection_reason VARCHAR(500) NULL,
    CONSTRAINT fk_res_doc_request FOREIGN KEY (request_id) REFERENCES residency_requests (id) ON DELETE CASCADE,
    CONSTRAINT fk_res_doc_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_doc_verified_by FOREIGN KEY (verified_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_res_doc_request (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS resident_invitations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    invited_by_user_id BIGINT NOT NULL,
    invitee_resident_id BIGINT NULL,
    invitee_name VARCHAR(120) NOT NULL,
    invitee_email VARCHAR(120) NULL,
    invitee_phone VARCHAR(20) NOT NULL,
    relationship_type VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    invitation_token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    residency_request_id BIGINT NULL,
    start_date DATE NOT NULL,
    expires_at DATETIME NOT NULL,
    accepted_at DATETIME NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_res_inv_token UNIQUE (invitation_token_hash),
    CONSTRAINT fk_res_inv_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_inv_by_user FOREIGN KEY (invited_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_inv_resident FOREIGN KEY (invitee_resident_id) REFERENCES residents (id) ON DELETE SET NULL,
    INDEX idx_res_inv_apartment (apartment_id),
    INDEX idx_res_inv_phone (invitee_phone),
    INDEX idx_res_inv_email (invitee_email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS residency_relationship_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    request_id BIGINT NULL,
    relation_category VARCHAR(30) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor_user_id BIGINT NULL,
    details VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_res_log_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_log_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_log_actor FOREIGN KEY (actor_user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_res_log_apartment (apartment_id),
    INDEX idx_res_log_resident (resident_id),
    INDEX idx_res_log_request (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
