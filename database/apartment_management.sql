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
    phone VARCHAR(20) NOT NULL,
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
    created_by_user_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_invoices_code UNIQUE (invoice_code),
    CONSTRAINT uk_invoices_apartment_period UNIQUE (apartment_id, billing_year, billing_month),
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
    CONSTRAINT uk_payments_tx_ref UNIQUE (transaction_reference),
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

SET FOREIGN_KEY_CHECKS = 1;
