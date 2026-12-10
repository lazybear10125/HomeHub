-- HomeHub PostgreSQL Migration V8: Chat Avatars, Message Edit/Delete, Moderation & User Blocks

ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS avatar_url VARCHAR(600);
ALTER TABLE chat_rooms ADD COLUMN IF NOT EXISTS last_message_sender_name VARCHAR(150);

ALTER TABLE chat_members ADD COLUMN IF NOT EXISTS is_banned BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE chat_members ADD COLUMN IF NOT EXISTS is_restricted BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE chat_members ADD COLUMN IF NOT EXISTS restricted_reason VARCHAR(300);
ALTER TABLE chat_members ADD COLUMN IF NOT EXISTS restricted_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE chat_members ADD COLUMN IF NOT EXISTS restricted_at TIMESTAMP;

ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS is_edited BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS edited_at TIMESTAMP;
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS deleted_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_chat_messages_room_deleted_id ON chat_messages (room_id, is_deleted, id DESC);

CREATE TABLE IF NOT EXISTS chat_user_blocks (
    id BIGSERIAL PRIMARY KEY,
    blocker_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_user_blocks_pair UNIQUE (blocker_user_id, blocked_user_id)
);
CREATE INDEX IF NOT EXISTS idx_chat_user_blocks_blocker ON chat_user_blocks (blocker_user_id);
CREATE INDEX IF NOT EXISTS idx_chat_user_blocks_blocked ON chat_user_blocks (blocked_user_id);
