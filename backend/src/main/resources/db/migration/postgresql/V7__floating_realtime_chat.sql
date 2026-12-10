-- HomeHub PostgreSQL Migration V7: Floating Realtime Community Chat

CREATE TABLE IF NOT EXISTS chat_rooms (
    id BIGSERIAL PRIMARY KEY,
    room_code VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    room_type VARCHAR(30) NOT NULL,
    floor_number INTEGER,
    building_id BIGINT REFERENCES buildings(id) ON DELETE SET NULL,
    is_system_default BOOLEAN NOT NULL DEFAULT false,
    is_private BOOLEAN NOT NULL DEFAULT false,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    last_message_id BIGINT,
    last_message_preview VARCHAR(255),
    last_message_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_chat_rooms_type_floor ON chat_rooms (room_type, floor_number);
CREATE INDEX IF NOT EXISTS idx_chat_rooms_last_msg ON chat_rooms (last_message_at DESC);

CREATE TABLE IF NOT EXISTS chat_members (
    id BIGSERIAL PRIMARY KEY,
    room_id BIGINT NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    member_role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    is_active BOOLEAN NOT NULL DEFAULT true,
    is_auto_managed BOOLEAN NOT NULL DEFAULT false,
    muted BOOLEAN NOT NULL DEFAULT false,
    last_read_message_id BIGINT,
    last_read_at TIMESTAMP,
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_members_room_user UNIQUE (room_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_chat_members_user_active ON chat_members (user_id, is_active);
CREATE INDEX IF NOT EXISTS idx_chat_members_room_active ON chat_members (room_id, is_active);

CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGSERIAL PRIMARY KEY,
    room_id BIGINT NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    sender_user_id BIGINT NOT NULL REFERENCES users(id),
    reply_to_message_id BIGINT REFERENCES chat_messages(id) ON DELETE SET NULL,
    client_message_id VARCHAR(80),
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    content TEXT,
    is_recalled BOOLEAN NOT NULL DEFAULT false,
    recalled_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    recalled_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_messages_client UNIQUE (room_id, sender_user_id, client_message_id)
);
CREATE INDEX IF NOT EXISTS idx_chat_messages_room_id ON chat_messages (room_id, id DESC);
CREATE INDEX IF NOT EXISTS idx_chat_messages_room_created ON chat_messages (room_id, created_at DESC);

CREATE TABLE IF NOT EXISTS chat_message_attachments (
    id BIGSERIAL PRIMARY KEY,
    message_id BIGINT NOT NULL REFERENCES chat_messages(id) ON DELETE CASCADE,
    room_id BIGINT NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    uploader_user_id BIGINT NOT NULL REFERENCES users(id),
    file_name VARCHAR(255) NOT NULL,
    stored_path VARCHAR(600) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    file_size BIGINT NOT NULL,
    attachment_kind VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_chat_attachments_message ON chat_message_attachments (message_id);
CREATE INDEX IF NOT EXISTS idx_chat_attachments_room ON chat_message_attachments (room_id);

CREATE TABLE IF NOT EXISTS chat_message_reads (
    id BIGSERIAL PRIMARY KEY,
    message_id BIGINT NOT NULL REFERENCES chat_messages(id) ON DELETE CASCADE,
    room_id BIGINT NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    read_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_reads_msg_user UNIQUE (message_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_chat_reads_room_user ON chat_message_reads (room_id, user_id);
CREATE INDEX IF NOT EXISTS idx_chat_reads_message ON chat_message_reads (message_id);

CREATE TABLE IF NOT EXISTS chat_pinned_messages (
    id BIGSERIAL PRIMARY KEY,
    room_id BIGINT NOT NULL REFERENCES chat_rooms(id) ON DELETE CASCADE,
    message_id BIGINT NOT NULL REFERENCES chat_messages(id) ON DELETE CASCADE,
    pinned_by_user_id BIGINT NOT NULL REFERENCES users(id),
    is_active BOOLEAN NOT NULL DEFAULT true,
    pinned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    unpinned_at TIMESTAMP,
    CONSTRAINT uk_chat_pinned_room_msg UNIQUE (room_id, message_id)
);
CREATE INDEX IF NOT EXISTS idx_chat_pinned_room_active ON chat_pinned_messages (room_id, is_active, pinned_at DESC);
