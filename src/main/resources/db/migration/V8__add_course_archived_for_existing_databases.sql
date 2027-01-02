-- Existing databases skip V1, so add the archive flag introduced after their schema was created.
ALTER TABLE courses ADD COLUMN IF NOT EXISTS archived BOOLEAN;
