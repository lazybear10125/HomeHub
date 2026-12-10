-- HomeHub MySQL/MariaDB Migration V8: Chat Avatars, Message Edit/Delete, Moderation & User Blocks

ALTER TABLE chat_rooms
    ADD COLUMN IF NOT EXISTS avatar_url VARCHAR(600) NULL,
    ADD COLUMN IF NOT EXISTS last_message_sender_name VARCHAR(150) NULL;

ALTER TABLE chat_members
    ADD COLUMN IF NOT EXISTS is_banned BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_restricted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS restricted_reason VARCHAR(300) NULL,
    ADD COLUMN IF NOT EXISTS restricted_by_user_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS restricted_at DATETIME NULL;

ALTER TABLE chat_messages
    ADD COLUMN IF NOT EXISTS is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS edited_at DATETIME NULL,
    ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS deleted_by_user_id BIGINT NULL,
    ADD COLUMN IF NOT EXISTS deleted_at DATETIME NULL;

CREATE TABLE IF NOT EXISTS chat_user_blocks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    blocker_user_id BIGINT NOT NULL,
    blocked_user_id BIGINT NOT NULL,
    reason VARCHAR(300) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_chat_user_blocks_pair (blocker_user_id, blocked_user_id),
    INDEX idx_chat_user_blocks_blocker (blocker_user_id),
    INDEX idx_chat_user_blocks_blocked (blocked_user_id),
    CONSTRAINT fk_chat_blocks_blocker FOREIGN KEY (blocker_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_blocks_blocked FOREIGN KEY (blocked_user_id) REFERENCES users(id) ON DELETE CASCADE
);
