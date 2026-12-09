-- Allow residents auto-linked from /auth/register or /api/users without phone or CCCD
ALTER TABLE residents
    MODIFY COLUMN phone VARCHAR(20) NULL,
    MODIFY COLUMN id_card_number VARCHAR(30) NULL;
