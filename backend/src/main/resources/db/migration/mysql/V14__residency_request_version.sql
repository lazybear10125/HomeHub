-- V14: Add optimistic locking version column to residency_requests
ALTER TABLE residency_requests
    ADD COLUMN version BIGINT NULL;
