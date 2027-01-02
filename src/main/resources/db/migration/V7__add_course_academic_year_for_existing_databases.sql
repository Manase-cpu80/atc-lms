-- Existing databases skip V1, so add the field introduced after their schema was created.
ALTER TABLE courses ADD COLUMN IF NOT EXISTS academic_year VARCHAR(20);
