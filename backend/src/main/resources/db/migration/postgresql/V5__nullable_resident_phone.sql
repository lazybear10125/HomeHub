-- Allow residents auto-linked from /auth/register or /api/users without phone or CCCD
ALTER TABLE residents ALTER COLUMN phone DROP NOT NULL;
ALTER TABLE residents ALTER COLUMN id_card_number DROP NOT NULL;
