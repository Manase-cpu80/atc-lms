-- Lecturer assignments are optional. This only relaxes a constraint and preserves all rows.
ALTER TABLE courses ALTER COLUMN instructor_id DROP NOT NULL;
