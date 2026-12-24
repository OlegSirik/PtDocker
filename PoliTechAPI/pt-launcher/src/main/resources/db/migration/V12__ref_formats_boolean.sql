INSERT INTO ref_formats (code, name) VALUES
('boolean', 'Логическое значение true/false')
ON CONFLICT (code) DO NOTHING;
