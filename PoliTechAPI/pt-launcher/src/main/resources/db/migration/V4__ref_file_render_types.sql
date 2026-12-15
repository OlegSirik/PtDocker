CREATE TABLE IF NOT EXISTS ref_file_render_types (
    code VARCHAR(30) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

INSERT INTO ref_file_render_types (code, name) VALUES
    ('FORM', 'Pdf form'),
    ('STATIC', 'Pdf Файл без обработки'),
    ('IOLIST1', 'Список застрахованных 1'),
    ('IOLIST2', 'Список застрахованных 2')
ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name;
