-- Mixed-use building zone model: Floors 1-4 COMMERCIAL, Floors 5+ RESIDENTIAL
ALTER TABLE floors ADD COLUMN IF NOT EXISTS zone_type VARCHAR(20) NOT NULL DEFAULT 'RESIDENTIAL';

UPDATE floors SET zone_type = 'COMMERCIAL' WHERE floor_number BETWEEN 1 AND 4;
UPDATE floors SET zone_type = 'RESIDENTIAL' WHERE floor_number >= 5;
