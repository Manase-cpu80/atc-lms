CREATE TABLE system_settings (
    setting_key VARCHAR(64) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

INSERT INTO system_settings (setting_key, setting_value, updated_at) VALUES
    ('college_name', 'ATC Learning', CURRENT_TIMESTAMP),
    ('logo_path', '/images/atc-logo.png', CURRENT_TIMESTAMP),
    ('current_semester', '', CURRENT_TIMESTAMP),
    ('upload_limit_bytes', '5242880', CURRENT_TIMESTAMP);
