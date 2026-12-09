CREATE TABLE ref_file_types (
    code VARCHAR(30) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

INSERT INTO ref_file_types (code, name) VALUES
('policy', 'договор страхования'),
('kid', 'КИД'),
('insuredlist1', 'Список застрахованных ( ФИО+Др)'),
('insuredlist2', 'Список застрахованных ( ФИО+Паспорт+Адрес+Др)');
