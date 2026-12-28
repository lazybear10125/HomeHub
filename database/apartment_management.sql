-- ============================================================================
-- BuildingCare - Apartment Management System
-- MySQL 8.0 Database Schema & Seed Data
-- ============================================================================

CREATE DATABASE IF NOT EXISTS buildingcare
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE buildingcare;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------------------------------------------------------
-- 1. users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(60) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(120) NULL,
    phone VARCHAR(20) NULL,
    avatar_url VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    last_login_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_status (status),
    INDEX idx_users_deleted_at (deleted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 2. roles
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(80) NOT NULL,
    zone_type VARCHAR(20) NOT NULL DEFAULT 'RESIDENTIAL',
    description VARCHAR(255) NULL,
    CONSTRAINT uk_roles_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 3. user_roles
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_roles UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 4. refresh_tokens (Supplementary: secure JWT refresh & logout revocation)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at DATETIME NOT NULL,
    revoked TINYINT(1) NOT NULL DEFAULT 0,
    revoked_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_refresh_tokens_user (user_id),
    INDEX idx_refresh_tokens_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 4b. password_reset_tokens (Password reset link tokens, stored as SHA-256 hash)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    used TINYINT(1) NOT NULL DEFAULT 0,
    used_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_password_reset_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_password_reset_tokens_user (user_id),
    INDEX idx_password_reset_tokens_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 5a. buildings
-- ----------------------------------------------------------------------------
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

-- ----------------------------------------------------------------------------
-- 5. floors
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS floors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    building_id BIGINT NULL,
    floor_number INT NOT NULL,
    name VARCHAR(80) NOT NULL,
    zone_type VARCHAR(20) NOT NULL DEFAULT 'RESIDENTIAL',
    description VARCHAR(255) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_floors_building_number UNIQUE (building_id, floor_number),
    CONSTRAINT fk_floors_building FOREIGN KEY (building_id) REFERENCES buildings (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 6. apartments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS apartments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    building_id BIGINT NOT NULL,
    floor_id BIGINT NOT NULL,
    floor_number INT NOT NULL,
    apartment_number VARCHAR(10) NOT NULL,
    apartment_code VARCHAR(30) NOT NULL,
    area DECIMAL(10, 2) NOT NULL,
    room_count INT NOT NULL DEFAULT 2,
    status VARCHAR(20) NOT NULL DEFAULT 'EMPTY',
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME NULL,
    CONSTRAINT uk_apartments_code UNIQUE (apartment_code),
    CONSTRAINT uk_apartments_building_floor_num UNIQUE (building_id, floor_number, apartment_number),
    CONSTRAINT fk_apartments_building FOREIGN KEY (building_id) REFERENCES buildings (id) ON DELETE RESTRICT,
    CONSTRAINT fk_apartments_floor FOREIGN KEY (floor_id) REFERENCES floors (id) ON DELETE RESTRICT,
    INDEX idx_apartments_building (building_id),
    INDEX idx_apartments_floor (floor_id),
    INDEX idx_apartments_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 7. residents
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS residents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    full_name VARCHAR(120) NOT NULL,
    id_card_number VARCHAR(30) NULL,
    date_of_birth DATE NULL,
    gender VARCHAR(15) NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(120) NULL,
    hometown VARCHAR(200) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME NULL,
    CONSTRAINT uk_residents_id_card UNIQUE (id_card_number),
    CONSTRAINT uk_residents_user UNIQUE (user_id),
    CONSTRAINT fk_residents_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_residents_phone (phone),
    INDEX idx_residents_name (full_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 8. apartment_residents (Residency history)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS apartment_residents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    relationship_type VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    is_primary TINYINT(1) NOT NULL DEFAULT 0,
    active TINYINT(1) NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    landlord_name VARCHAR(120) NULL,
    landlord_phone VARCHAR(20) NULL,
    source_request_id BIGINT NULL,
    approved_by BIGINT NULL,
    approved_at DATETIME NULL,
    note VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_apt_res_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_apt_res_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_apt_res_approved_by FOREIGN KEY (approved_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_apt_res_apartment_active (apartment_id, active),
    INDEX idx_apt_res_resident_active (resident_id, active),
    INDEX idx_apt_res_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 8b. apartment_owners (Verified ownership history, separated from residency)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS apartment_owners (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    ownership_type VARCHAR(20) NOT NULL DEFAULT 'SOLE',
    ownership_percentage DECIMAL(5, 2) NOT NULL DEFAULT 100.00,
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

-- ----------------------------------------------------------------------------
-- 8c. residency_requests (Verification workflow for ownership/tenancy/member)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS residency_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    request_type VARCHAR(30) NOT NULL,
    relationship_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    channel VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    created_by BIGINT NULL,
    active_dedupe_key VARCHAR(120) NULL,
    also_residing TINYINT(1) NOT NULL DEFAULT 0,
    ownership_type VARCHAR(20) NULL,
    ownership_percentage DECIMAL(5, 2) NULL,
    ownership_certificate_no VARCHAR(100) NULL,
    landlord_name VARCHAR(120) NULL,
    landlord_phone VARCHAR(20) NULL,
    sponsor_name VARCHAR(120) NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    id_card_number VARCHAR(30) NULL,
    note VARCHAR(500) NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by BIGINT NULL,
    reviewed_at DATETIME NULL,
    rejection_reason VARCHAR(500) NULL,
    resubmitted_count INT NOT NULL DEFAULT 0,
    version BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_res_req_active_dedupe UNIQUE (active_dedupe_key),
    CONSTRAINT fk_res_req_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_req_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_res_req_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_res_req_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_res_req_status (status),
    INDEX idx_res_req_resident (resident_id),
    INDEX idx_res_req_apartment (apartment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 8d. residency_documents (Protected verification documents)
-- ----------------------------------------------------------------------------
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

-- ----------------------------------------------------------------------------
-- 8e. resident_invitations (Owner / Manager invitations for family members)
-- ----------------------------------------------------------------------------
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

-- ----------------------------------------------------------------------------
-- 8f. residency_relationship_logs (Immutable audit history of relationship changes)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS residency_relationship_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    request_id BIGINT NULL,
    relation_category VARCHAR(30) NOT NULL,
    action VARCHAR(50) NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NULL,
    reason VARCHAR(500) NULL,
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

-- ----------------------------------------------------------------------------
-- 9. vehicles
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS vehicles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    vehicle_type VARCHAR(20) NOT NULL,
    license_plate VARCHAR(30) NOT NULL,
    brand VARCHAR(60) NULL,
    model VARCHAR(60) NULL,
    color VARCHAR(30) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    registered_at DATE NOT NULL,
    deactivated_at DATE NULL,
    note VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_vehicles_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_vehicles_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    INDEX idx_vehicles_license_plate (license_plate),
    INDEX idx_vehicles_apartment_status (apartment_id, status),
    INDEX idx_vehicles_resident (resident_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 10. complaint_categories
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_complaint_categories_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 11. complaints
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaints (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30) NOT NULL,
    apartment_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    hvac_equipment_id BIGINT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    location_detail VARCHAR(255) NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    rejection_reason VARCHAR(500) NULL,
    resolution_summary TEXT NULL,
    ai_summary VARCHAR(500) NULL,
    ai_suggested_priority VARCHAR(20) NULL,
    ai_suggested_category_code VARCHAR(40) NULL,
    client_request_id VARCHAR(64) NULL,
    due_date DATETIME NULL,
    resolved_at DATETIME NULL,
    closed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_complaints_code UNIQUE (code),
    CONSTRAINT uk_complaints_resident_client_req UNIQUE (resident_id, client_request_id),
    CONSTRAINT fk_complaints_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_complaints_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT,
    CONSTRAINT fk_complaints_category FOREIGN KEY (category_id) REFERENCES complaint_categories (id) ON DELETE RESTRICT,
    INDEX idx_complaints_status (status),
    INDEX idx_complaints_priority (priority),
    INDEX idx_complaints_apartment (apartment_id),
    INDEX idx_complaints_resident (resident_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 12. complaint_attachments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_attachments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    uploaded_by_user_id BIGINT NOT NULL,
    attachment_stage VARCHAR(20) NOT NULL DEFAULT 'REPORT',
    file_url VARCHAR(500) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(100) NULL,
    file_size BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_c_attach_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_c_attach_user FOREIGN KEY (uploaded_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_c_attach_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 13. complaint_assignments (Assignment history)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    technician_id BIGINT NOT NULL,
    assigned_by_user_id BIGINT NOT NULL,
    assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    accepted_at DATETIME NULL,
    due_date DATETIME NULL,
    is_current TINYINT(1) NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    note VARCHAR(500) NULL,
    CONSTRAINT fk_c_assign_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_c_assign_tech FOREIGN KEY (technician_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_c_assign_by FOREIGN KEY (assigned_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_c_assign_tech_current (technician_id, is_current),
    INDEX idx_c_assign_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 14. complaint_comments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_comments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_c_comment_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_c_comment_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_c_comment_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 15. complaint_status_history
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    changed_by_user_id BIGINT NOT NULL,
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_c_hist_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_c_hist_user FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_c_hist_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 16. complaint_ratings
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_ratings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    rating INT NOT NULL,
    feedback VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_c_rating_complaint UNIQUE (complaint_id),
    CONSTRAINT fk_c_rating_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_c_rating_resident FOREIGN KEY (resident_id) REFERENCES residents (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 17. fee_types
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fee_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    unit VARCHAR(40) NOT NULL,
    calculation_method VARCHAR(30) NOT NULL,
    default_unit_price DECIMAL(15, 2) NOT NULL,
    category VARCHAR(40) NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_fee_types_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 18. invoices
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS invoices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_code VARCHAR(40) NOT NULL,
    apartment_id BIGINT NOT NULL,
    billing_month INT NOT NULL,
    billing_year INT NOT NULL,
    due_date DATE NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    paid_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    remaining_amount DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(25) NOT NULL DEFAULT 'UNPAID',
    note VARCHAR(500) NULL,
    active_period_key VARCHAR(64) NULL,
    created_by_user_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_invoices_code UNIQUE (invoice_code),
    CONSTRAINT uk_invoices_active_period UNIQUE (active_period_key),
    CONSTRAINT fk_invoices_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_invoices_created_by FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_invoices_status (status),
    INDEX idx_invoices_period (billing_year, billing_month),
    INDEX idx_invoices_due_date (due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 19. invoice_items (Unit price snapshots)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS invoice_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    fee_type_id BIGINT NOT NULL,
    fee_name_snapshot VARCHAR(120) NOT NULL,
    unit_snapshot VARCHAR(40) NOT NULL,
    calculation_method_snapshot VARCHAR(30) NOT NULL,
    quantity DECIMAL(12, 2) NOT NULL DEFAULT 1.00,
    unit_price_snapshot DECIMAL(15, 2) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    note VARCHAR(255) NULL,
    calculation_detail_json TEXT NULL,
    CONSTRAINT fk_invoice_items_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id) ON DELETE CASCADE,
    CONSTRAINT fk_invoice_items_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types (id) ON DELETE RESTRICT,
    INDEX idx_invoice_items_invoice (invoice_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 20. payment_accounts (Supplementary: bank accounts & QR config)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payment_accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bank_name VARCHAR(120) NOT NULL,
    bank_code VARCHAR(30) NOT NULL,
    account_number VARCHAR(50) NOT NULL,
    account_holder VARCHAR(120) NOT NULL,
    qr_template_url VARCHAR(500) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 21. payments
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_code VARCHAR(40) NOT NULL,
    invoice_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    payment_method VARCHAR(25) NOT NULL,
    status VARCHAR(25) NOT NULL DEFAULT 'PENDING',
    transaction_reference VARCHAR(100) NULL,
    active_tx_reference VARCHAR(100) NULL,
    version BIGINT NULL,
    transfer_content VARCHAR(200) NULL,
    proof_image_url VARCHAR(500) NULL,
    note VARCHAR(500) NULL,
    rejection_reason VARCHAR(500) NULL,
    recorded_by_user_id BIGINT NOT NULL,
    confirmed_by_user_id BIGINT NULL,
    paid_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_payments_code UNIQUE (payment_code),
    CONSTRAINT uk_payments_active_tx_ref UNIQUE (active_tx_reference),
    CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_recorded_by FOREIGN KEY (recorded_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payments_confirmed_by FOREIGN KEY (confirmed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_payments_invoice (invoice_id),
    INDEX idx_payments_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 22. announcements
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    target_type VARCHAR(30) NOT NULL DEFAULT 'ALL_RESIDENTS',
    target_role VARCHAR(30) NULL,
    target_apartment_id BIGINT NULL,
    announcement_type VARCHAR(30) NOT NULL DEFAULT 'GENERAL',
    created_by_user_id BIGINT NOT NULL,
    published_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_announcements_apartment FOREIGN KEY (target_apartment_id) REFERENCES apartments (id) ON DELETE SET NULL,
    CONSTRAINT fk_announcements_user FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_announcements_published (published_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 23. notifications
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    content VARCHAR(500) NOT NULL,
    type VARCHAR(30) NOT NULL DEFAULT 'SYSTEM',
    reference_type VARCHAR(40) NULL,
    reference_id BIGINT NULL,
    is_read TINYINT(1) NOT NULL DEFAULT 0,
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_notifications_user_read (user_id, is_read),
    INDEX idx_notifications_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 24. activity_logs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS activity_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    username VARCHAR(60) NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NULL,
    entity_id BIGINT NULL,
    details VARCHAR(1000) NULL,
    ip_address VARCHAR(60) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_activity_logs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_activity_logs_user (user_id),
    INDEX idx_activity_logs_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 25. system_settings (Supplementary: general system configuration)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS system_settings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key VARCHAR(80) NOT NULL,
    setting_value VARCHAR(500) NOT NULL,
    description VARCHAR(255) NULL,
    updated_by_user_id BIGINT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_system_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_system_settings_user FOREIGN KEY (updated_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- SEED DATA: Roles, Default Categories, Default Fee Types, System Settings
-- ============================================================================

INSERT INTO roles (code, name, description) VALUES
('ADMIN', 'Quản trị hệ thống', 'Toàn quyền quản trị tài khoản, vai trò, cấu hình và nhật ký'),
('MANAGER', 'Ban quản lý', 'Quản lý tầng, căn hộ, cư dân, phương tiện, phản ánh và thông báo'),
('ACCOUNTANT', 'Kế toán', 'Quản lý biểu phí, hóa đơn, thanh toán, công nợ và báo cáo tài chính'),
('TECHNICIAN', 'Nhân viên kỹ thuật', 'Tiếp nhận và xử lý sự cố, phản ánh được phân công'),
('RESIDENT', 'Cư dân', 'Xem căn hộ, hóa đơn, thanh toán, phản ánh và thông báo cá nhân')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO complaint_categories (code, name, description, active) VALUES
('TECHNICAL', 'Kỹ thuật', 'Sự cố thang máy, cửa, thiết bị tòa nhà, kết cấu căn hộ', 1),
('CLEANING', 'Vệ sinh', 'Vệ sinh hành lang, khu vực chung, thu gom rác thải', 1),
('SECURITY', 'An ninh', 'Camera, thẻ từ, kiểm soát ra vào, trật tự khu vực chung', 1),
('ENVIRONMENT', 'Môi trường', 'Tiếng ồn, mùi hôi, cây xanh, côn trùng', 1),
('UTILITIES', 'Điện nước', 'Mất điện, rò rỉ nước, chiếu sáng, cấp thoát nước', 1),
('OTHER', 'Dịch vụ khác', 'Các yêu cầu và phản ánh dịch vụ khác', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO fee_types (code, name, unit, calculation_method, default_unit_price, category, active, description) VALUES
('MANAGEMENT_FEE', 'Phí quản lý chung cư', 'm2', 'PER_SQM', 12000.00, 'MANAGEMENT', 1, 'Phí quản lý vận hành tính theo diện tích căn hộ'),
('MOTORBIKE_PARKING', 'Phí gửi xe máy', 'xe/tháng', 'PER_VEHICLE', 120000.00, 'MOTORBIKE_PARKING', 1, 'Phí trông giữ xe máy hàng tháng'),
('CAR_PARKING', 'Phí gửi ô tô', 'xe/tháng', 'PER_VEHICLE', 1200000.00, 'CAR_PARKING', 1, 'Phí trông giữ ô tô hàng tháng'),
('ELECTRICITY', 'Phí điện sinh hoạt', 'kWh', 'USAGE', 3000.00, 'ELECTRICITY', 1, 'Phí điện tiêu thụ theo chỉ số'),
('WATER', 'Phí nước sinh hoạt', 'm3', 'USAGE', 18000.00, 'WATER', 1, 'Phí nước sinh hoạt theo khối'),
('CLEANING_SERVICE', 'Phí vệ sinh công cộng', 'căn hộ/tháng', 'FIXED', 50000.00, 'OTHER', 1, 'Phí dịch vụ vệ sinh định kỳ cố định')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO system_settings (setting_key, setting_value, description) VALUES
('BUILDING_NAME', 'BuildingCare Residence', 'Tên tòa nhà hiển thị trên hệ thống'),
('BUILDING_ADDRESS', '128 Nguyễn Văn Cừ, Quận Long Biên, Hà Nội', 'Địa chỉ tòa nhà'),
('ALLOW_PARTIAL_PAYMENT', 'true', 'Cho phép thanh toán một phần hóa đơn'),
('INVOICE_DUE_DAYS', '15', 'Số ngày hạn thanh toán mặc định kể từ ngày lập hóa đơn'),
('MAX_UPLOAD_SIZE_MB', '5', 'Dung lượng tối đa của mỗi tệp đính kèm (MB)')
ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value);

INSERT INTO payment_accounts (bank_name, bank_code, account_number, account_holder, qr_template_url, active) VALUES
('Vietcombank', 'VCB', '1029384756', 'BAN QUAN LY BUILDINGCARE', 'https://img.vietqr.io/image/VCB-1029384756-compact2.png', 1);

-- ============================================================================
-- Supplementary Tables Synchronized with JPA Entities (V1-V11)
-- ============================================================================

CREATE TABLE IF NOT EXISTS acceptance_records (round_number integer not null, approved_at datetime(6), approved_by_user_id bigint, created_at datetime(6) not null, id bigint not null auto_increment, inspection_request_id bigint not null, prepared_by_user_id bigint not null, updated_at datetime(6) not null, version bigint, decision varchar(25) not null, record_code varchar(50) not null, title varchar(250) not null, manager_note varchar(1000), ai_overall_comment TEXT, ai_recommendations TEXT, content TEXT not null, ai_suggested_decision enum ('MANUAL_REVIEW','NEEDS_REWORK','PASS'), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS apartment_contracts (also_residing bit not null, contract_value decimal(18,2), end_date date, last_expiry_alert_days integer, ownership_percentage decimal(5,2), signed_date date, start_date date not null, apartment_id bigint not null, created_at datetime(6) not null, created_by_user_id bigint not null, deleted_at datetime(6), document_file_size bigint, id bigint not null auto_increment, linked_owner_id bigint, linked_residency_id bigint, residency_request_id bigint, signer_resident_id bigint, terminated_at datetime(6), terminated_by_user_id bigint, updated_at datetime(6) not null, verified_at datetime(6), verified_by_user_id bigint, version bigint not null, signer_phone varchar(20), signer_id_card varchar(30), sync_source varchar(30) not null, contract_code varchar(50) not null, document_content_type varchar(100), signer_email varchar(120), signer_name varchar(120) not null, document_stored_path varchar(500), rejection_reason varchar(500), termination_reason varchar(500), note varchar(1000), document_file_name varchar(255), contract_type enum ('OTHER','RENT','SALE') not null, signer_role enum ('BUYER','OTHER','REPRESENTATIVE','TENANT') not null, status enum ('ACTIVE','DRAFT','EXPIRED','NEED_MORE_INFO','PENDING','REJECTED','TERMINATED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS building_assets (installed_date date, building_id bigint, created_at datetime(6) not null, id bigint not null auto_increment, updated_at datetime(6) not null, status varchar(30) not null, category varchar(40) not null, code varchar(40) not null, serial_number varchar(100), name varchar(150) not null, location varchar(200), note varchar(500), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS building_documents (published bit not null, created_at datetime(6) not null, file_size bigint not null, id bigint not null auto_increment, updated_at datetime(6) not null, uploaded_by_user_id bigint, category varchar(40) not null, content_type varchar(100), title varchar(200) not null, description varchar(500), stored_path varchar(500) not null, content_summary varchar(2000), file_name varchar(255) not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_members (is_active bit not null, is_auto_managed bit not null, is_banned bit not null, is_restricted bit not null, muted bit not null, id bigint not null auto_increment, joined_at datetime(6) not null, last_read_at datetime(6), last_read_message_id bigint, restricted_at datetime(6), restricted_by_user_id bigint, room_id bigint not null, updated_at datetime(6) not null, user_id bigint not null, restricted_reason varchar(300), member_role enum ('ADMIN','MEMBER','OWNER') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_message_attachments (created_at datetime(6) not null, file_size bigint not null, id bigint not null auto_increment, message_id bigint not null, room_id bigint not null, uploader_user_id bigint not null, content_type varchar(120) not null, stored_path varchar(600) not null, file_name varchar(255) not null, attachment_kind enum ('FILE','IMAGE') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_message_reads (id bigint not null auto_increment, message_id bigint not null, read_at datetime(6) not null, room_id bigint not null, user_id bigint not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_messages (is_deleted bit not null, is_edited bit not null, is_recalled bit not null, created_at datetime(6) not null, deleted_at datetime(6), deleted_by_user_id bigint, edited_at datetime(6), id bigint not null auto_increment, recalled_at datetime(6), recalled_by_user_id bigint, reply_to_message_id bigint, room_id bigint not null, sender_user_id bigint not null, updated_at datetime(6) not null, client_message_id varchar(80), content TEXT, message_type enum ('FILE','IMAGE','MIXED','SYSTEM','TEXT') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_pinned_messages (is_active bit not null, id bigint not null auto_increment, message_id bigint not null, pinned_at datetime(6) not null, pinned_by_user_id bigint not null, room_id bigint not null, unpinned_at datetime(6), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_rooms (floor_number integer, is_private bit not null, is_system_default bit not null, building_id bigint, created_at datetime(6) not null, created_by_user_id bigint, id bigint not null auto_increment, last_message_at datetime(6), last_message_id bigint, updated_at datetime(6) not null, room_code varchar(80) not null, last_message_sender_name varchar(150), name varchar(150) not null, description varchar(500), avatar_url varchar(600), last_message_preview varchar(255), room_type enum ('COMMUNITY','CUSTOM_GROUP','DIRECT','FLOOR','INTERNAL_MANAGEMENT','INTERNAL_TECHNICIAN') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_user_blocks (blocked_user_id bigint not null, blocker_user_id bigint not null, created_at datetime(6) not null, id bigint not null auto_increment, reason varchar(300), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS contract_histories (actor_user_id bigint, contract_id bigint not null, created_at datetime(6) not null, id bigint not null auto_increment, from_status varchar(30), to_status varchar(30), action varchar(50) not null, reason varchar(500), detail varchar(1000), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS finance_notification_recipients (apartment_id bigint not null, created_at datetime(6) not null, finance_notification_id bigint not null, id bigint not null auto_increment, notification_id bigint, resident_user_id bigint not null, delivery_status varchar(20) not null, error_message varchar(300), invoice_ids_csv varchar(1000) not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS finance_notifications (ai_generated bit not null, billing_month integer, billing_year integer, failed_count integer not null, sent_count integer not null, total_recipients integer not null, apartment_id bigint, created_at datetime(6) not null, created_by_user_id bigint not null, id bigint not null auto_increment, reviewed_at datetime(6), reviewed_by_user_id bigint, sent_at datetime(6), sent_by_user_id bigint, updated_at datetime(6) not null, version bigint, suggested_tone varchar(60), ai_model varchar(80), title varchar(200) not null, failure_reason varchar(500), payment_reminder varchar(500), recommendation varchar(500), summary varchar(1000) not null, invoice_ids_csv varchar(2000) not null, description TEXT not null, status enum ('DRAFT','FAILED','REVIEWED','SENT') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS google_sheets_config (enabled bit not null, paused bit not null, sync_interval_seconds integer not null, id bigint not null auto_increment, last_sync_at datetime(6), updated_at datetime(6) not null, updated_by_user_id bigint, sync_mode varchar(20) not null, last_cursor varchar(120), spreadsheet_id varchar(180), spreadsheet_name varchar(200), enabled_modules varchar(1000), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS google_sheets_conflicts (created_at datetime(6) not null, entity_id bigint not null, id bigint not null auto_increment, local_version bigint, remote_version bigint, resolved_at datetime(6), resolved_by_user_id bigint, status varchar(35) not null, module_name varchar(40) not null, sheet_name varchar(80) not null, stable_key varchar(80) not null, resolution_note varchar(500), local_snapshot_json TEXT, remote_snapshot_json TEXT, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS google_sheets_entity_mappings (entity_id bigint not null, id bigint not null auto_increment, last_synced_at datetime(6), last_synced_version bigint, last_sync_source varchar(30), module_name varchar(40) not null, sheet_name varchar(80) not null, stable_key varchar(80) not null, last_remote_hash varchar(128), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS google_sheets_sync_logs (failed_count integer not null, success_count integer not null, actor_user_id bigint, finished_at datetime(6), id bigint not null auto_increment, started_at datetime(6) not null, status varchar(20) not null, sync_mode varchar(20) not null, direction varchar(30) not null, module_name varchar(40) not null, actor_username varchar(80), sheet_name varchar(80), error_message varchar(1000), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS google_sheets_sync_queue (retry_count integer not null, created_at datetime(6) not null, entity_id bigint not null, id bigint not null auto_increment, next_retry_at datetime(6), updated_at datetime(6) not null, action varchar(20) not null, status varchar(20) not null, module_name varchar(40) not null, last_error varchar(1000), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_ai_recommendations (confidence decimal(4,2), estimated_energy_consumption decimal(10,2), target_temperature decimal(5,2), applied_at datetime(6), created_at datetime(6) not null, id bigint not null auto_increment, simulation_id bigint not null, source_engine varchar(30) not null, recommendation_type varchar(40) not null, optimization_objective varchar(80), safety_note varchar(500), explanation TEXT, input_snapshot TEXT, proposed_configuration TEXT, fan_level enum ('AUTO','HIGH','LOW','MEDIUM'), recommended_mode enum ('AUTO','COOLING','FAN_ONLY','HEATING','OFF'), status enum ('APPLIED','EXPIRED','INVALID','PENDING','REJECTED') not null, ventilation_level enum ('AUTO','HIGH','LOW','MEDIUM'), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_anomalies (detected_at datetime(6) not null, equipment_id bigint, id bigint not null auto_increment, resolved_at datetime(6), simulation_id bigint not null, anomaly_type varchar(50) not null, description TEXT not null, recommendation TEXT, severity enum ('CRITICAL','HIGH','LOW','MEDIUM') not null, status enum ('ACKNOWLEDGED','OPEN','RESOLVED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_configurations (ai_decision_interval_seconds integer not null, max_co2 integer not null, max_energy_consumption decimal(10,2) not null, max_humidity decimal(5,2) not null, max_target_temp decimal(5,2) not null, min_target_temp decimal(5,2) not null, sensor_retention_hours integer not null, target_temperature decimal(5,2) not null, allowed_end_hour varchar(5) not null, allowed_start_hour varchar(5) not null, id bigint not null auto_increment, simulation_id bigint not null, updated_at datetime(6) not null, allowed_operating_modes varchar(120) not null, operating_schedule varchar(200), control_mode enum ('AI_ASSISTED','AI_AUTOMATIC','MANUAL') not null, fan_level enum ('AUTO','HIGH','LOW','MEDIUM') not null, max_fan_level enum ('AUTO','HIGH','LOW','MEDIUM') not null, operating_mode enum ('AUTO','COOLING','FAN_ONLY','HEATING','OFF') not null, ventilation_level enum ('AUTO','HIGH','LOW','MEDIUM') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_equipment (floor_number integer, installation_date date, warranty_expiry_date date, assigned_technician_id bigint, created_at datetime(6) not null, deleted_at datetime(6), id bigint not null auto_increment, updated_at datetime(6) not null, equipment_code varchar(40) not null, maintenance_status varchar(40) not null, rated_capacity varchar(80), manufacturer varchar(100), model varchar(100), serial_number varchar(100), building_name varchar(120), zone_name varchar(120), location varchar(150), name varchar(150) not null, description varchar(600), equipment_type enum ('AHU','CHILLED_WATER_PUMP','CHILLER','COOLING_TOWER','FCU','SENSOR') not null, operating_status enum ('FAULT','MAINTENANCE','RUNNING','STOPPED','WARNING') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_maintenance_history (cost decimal(14,2), duration_minutes integer, created_at datetime(6) not null, equipment_id bigint not null, id bigint not null auto_increment, maintenance_date datetime(6) not null, plan_id bigint, technician_id bigint, result varchar(40) not null, description varchar(500) not null, notes TEXT, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_maintenance_plans (scheduled_date date not null, assigned_technician_id bigint, created_at datetime(6) not null, created_by_id bigint, equipment_id bigint not null, id bigint not null auto_increment, updated_at datetime(6) not null, description varchar(500) not null, maintenance_type enum ('CORRECTIVE','INSPECTION','PREVENTIVE') not null, priority enum ('HIGH','LOW','MEDIUM','URGENT') not null, status enum ('CANCELLED','COMPLETED','IN_PROGRESS','PLANNED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_operating_schedules (enabled bit not null, end_time time(6) not null, holiday_only bit not null, start_time time(6) not null, target_temperature decimal(5,2) not null, id bigint not null auto_increment, simulation_id bigint not null, day_of_week varchar(20) not null, schedule_name varchar(120) not null, operating_mode enum ('AUTO','COOLING','FAN_ONLY','HEATING','OFF') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_operation_history (created_at datetime(6) not null, id bigint not null auto_increment, simulation_id bigint not null, decision_source varchar(40) not null, actor_username varchar(60), configuration_snapshot TEXT, explanation TEXT, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_sensor_data (air_quality_index integer not null, co2 integer not null, cooling_load decimal(10,2) not null, energy_consumption decimal(10,2) not null, humidity decimal(6,2) not null, occupancy integer not null, outdoor_humidity decimal(6,2) not null, outdoor_temperature decimal(6,2) not null, target_temperature decimal(6,2) not null, temperature decimal(6,2) not null, equipment_id bigint, id bigint not null auto_increment, recorded_at datetime(6) not null, simulation_id bigint not null, operating_mode enum ('AUTO','COOLING','FAN_ONLY','HEATING','OFF') not null, operating_status enum ('FAULT','MAINTENANCE','RUNNING','STOPPED','WARNING') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS hvac_simulations (ai_degraded bit not null, simulation_speed integer not null, created_at datetime(6) not null, current_sim_time datetime(6) not null, deterministic_seed bigint, id bigint not null auto_increment, last_ai_decision_at datetime(6), tick_count bigint not null, updated_at datetime(6) not null, ai_status_message varchar(300), scenario enum ('EQUIPMENT_FAULT','HIGH_HUMIDITY','HIGH_OCCUPANCY','HOT_WEATHER','NORMAL_OPERATION','POOR_AIR_QUALITY') not null, simulation_status enum ('RUNNING','STOPPED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inspection_ai_analyses (ai_generated bit not null, completion_percentage integer not null, round_number integer not null, created_at datetime(6) not null, id bigint not null auto_increment, inspection_request_id bigint not null, model_name varchar(80), fallback_reason varchar(500), summary varchar(1000) not null, failed_items_json TEXT, issues_json TEXT, missing_evidence_json TEXT, overall_assessment TEXT not null, passed_items_json TEXT, recommendations_json TEXT, risk_level enum ('HIGH','LOW','MEDIUM') not null, suggested_decision enum ('MANUAL_REVIEW','NEEDS_REWORK','PASS') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inspection_checklist_items (ai_generated bit not null, item_order integer not null, mandatory bit not null, id bigint not null auto_increment, inspection_request_id bigint not null, updated_at datetime(6) not null, criteria_name varchar(250) not null, evidence_image_url varchar(500), remediation_suggestion varchar(500), note varchar(1000), requirement_description varchar(1000) not null, result enum ('FAIL','NOT_APPLICABLE','PASS','PENDING') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inspection_histories (round_number integer not null, actor_user_id bigint not null, created_at datetime(6) not null, id bigint not null auto_increment, inspection_request_id bigint not null, action varchar(60) not null, note varchar(1000), from_status enum ('AI_ANALYZING','APPROVED','DRAFT','INSPECTION_IN_PROGRESS','NEEDS_REWORK','PENDING_APPROVAL','REJECTED'), to_status enum ('AI_ANALYZING','APPROVED','DRAFT','INSPECTION_IN_PROGRESS','NEEDS_REWORK','PENDING_APPROVAL','REJECTED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS inspection_requests (rework_round integer not null, asset_id bigint, assigned_technician_id bigint not null, complaint_id bigint, created_at datetime(6) not null, created_by_user_id bigint not null, floor_id bigint, id bigint not null auto_increment, inspector_id bigint, maintenance_schedule_id bigint, requested_at datetime(6) not null, updated_at datetime(6) not null, version bigint, work_completed_at datetime(6), request_code varchar(40) not null, location_detail varchar(200), title varchar(200) not null, rework_reason varchar(1000), execution_summary varchar(2000) not null, evidence_images_json TEXT, status enum ('AI_ANALYZING','APPROVED','DRAFT','INSPECTION_IN_PROGRESS','NEEDS_REWORK','PENDING_APPROVAL','REJECTED') not null, work_type enum ('ELECTRICAL_MAINTENANCE','ELEVATOR_MAINTENANCE','FIRE_SAFETY_CHECK','GENERAL_REPAIR','HVAC_REPAIR','LIGHTING_REPAIR','PLUMBING_MAINTENANCE','VENTILATION_REPAIR') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS maintenance_logs (cost decimal(15,2) not null, asset_id bigint not null, id bigint not null auto_increment, performed_at datetime(6) not null, performed_by_user_id bigint not null, schedule_id bigint, result varchar(30) not null, summary varchar(1000) not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS maintenance_schedules (active bit not null, frequency_days integer not null, next_due_date date not null, asset_id bigint not null, assigned_technician_id bigint, created_at datetime(6) not null, id bigint not null auto_increment, last_completed_at datetime(6), updated_at datetime(6) not null, title varchar(180) not null, description varchar(500), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS technician_profiles (max_concurrent_tasks integer not null, created_at datetime(6) not null, id bigint not null auto_increment, team_id bigint, updated_at datetime(6) not null, user_id bigint not null, employee_code varchar(30) not null, note varchar(500), skills_csv varchar(500), primary_specialty enum ('ELECTRICAL','EQUIPMENT','GENERAL_MAINTENANCE','HVAC','PLUMBING') not null, shift enum ('AFTERNOON','FULL_DAY','MORNING','NIGHT') not null, work_status enum ('AVAILABLE','BUSY','ON_LEAVE','SUSPENDED') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS technician_teams (active bit not null, created_at datetime(6) not null, id bigint not null auto_increment, lead_technician_id bigint, code varchar(40) not null, name varchar(120) not null, description varchar(400), specialty enum ('ELECTRICAL','EQUIPMENT','GENERAL_MAINTENANCE','HVAC','PLUMBING') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utility_billing_periods (auto_generated bit not null, billing_month integer not null, billing_year integer not null, end_date date not null, reminder_sent bit not null, start_date date not null, total_apartments integer not null, assigned_user_id bigint, created_at datetime(6) not null, created_by_user_id bigint, id bigint not null auto_increment, lock_at datetime(6), reminder_at datetime(6), updated_at datetime(6) not null, note varchar(500), status enum ('CLOSED','LOCKED','OPEN') not null, utility_type enum ('ELECTRICITY','WATER') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utility_meter_readings (ai_confidence decimal(5,4), ai_detected_index decimal(12,2), anomaly_flag bit not null, billing_month integer not null, billing_year integer not null, calculated_subtotal decimal(15,2), calculated_surcharge_amount decimal(15,2), calculated_total_amount decimal(15,2), calculated_vat_amount decimal(15,2), consumption decimal(12,2) not null, current_index decimal(12,2), previous_index decimal(12,2) not null, ai_detected_at datetime(6), apartment_id bigint not null, assigned_technician_id bigint, billed_at datetime(6), billed_invoice_id bigint, confirmed_at datetime(6), confirmed_by_user_id bigint, id bigint not null auto_increment, period_id bigint, recorded_at datetime(6), recorded_by_user_id bigint, tariff_id bigint, ai_image_quality varchar(40), ai_method varchar(50), tariff_code_snapshot varchar(50), ai_model varchar(80), anomaly_reason varchar(300), ai_raw_note varchar(500), meter_image_url varchar(500), note varchar(255), tariff_breakdown_json TEXT, ai_detected_utility_type enum ('ELECTRICITY','WATER'), status enum ('ANOMALY','BILLED','CONFIRMED','NOT_RECORDED','PENDING_CONFIRMATION','RECORDED') not null, utility_type enum ('ELECTRICITY','WATER') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utility_tariff_histories (changed_by_user_id bigint, created_at datetime(6) not null, id bigint not null auto_increment, tariff_id bigint not null, action varchar(30) not null, tariff_code varchar(50) not null, changed_by_name varchar(120), note varchar(300), snapshot_json TEXT not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utility_tariff_tiers (max_units decimal(12,2), min_units decimal(12,2) not null, tier_order integer not null, unit_price decimal(15,2) not null, id bigint not null auto_increment, tariff_id bigint not null, label varchar(80), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utility_tariffs (active bit not null, effective_from date not null, effective_to date, fixed_unit_price decimal(15,2), surcharge_fixed decimal(15,2) not null, surcharge_percent decimal(5,2) not null, vat_percent decimal(5,2) not null, created_at datetime(6) not null, created_by_user_id bigint, id bigint not null auto_increment, updated_at datetime(6) not null, updated_by_user_id bigint, code varchar(50) not null, name varchar(150) not null, description varchar(500), pricing_method enum ('FLAT','TIERED') not null, utility_type enum ('ELECTRICITY','WATER') not null, primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS work_order_assignment_logs (is_primary bit not null, assigned_by_user_id bigint not null, complaint_id bigint not null, created_at datetime(6) not null, id bigint not null auto_increment, team_id bigint, technician_id bigint not null, action varchar(40) not null, note varchar(500), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS work_order_participants (active bit not null, is_primary bit not null, assigned_at datetime(6) not null, assigned_by_user_id bigint not null, complaint_id bigint not null, id bigint not null auto_increment, technician_id bigint not null, after_image_url varchar(500), before_image_url varchar(500), initial_condition varchar(500), materials_used varchar(500), repair_log varchar(1000), primary key (id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
