-- INSURANCE_CONTRACT model+attrs: loaded from bootstrap/Metadata/Insurance_contract.json
-- by InitialDataBootstrapRunner (same pattern as products / LOBs).
INSERT INTO mt_contract_model (tid, code, name) values(1, 'PARTY', 'Участник договора');
INSERT INTO mt_contract_model (tid, code, name) values(1, 'DOCUMENT', 'Документ');
INSERT INTO mt_contract_model (tid, code, name) values(1, 'ADDRESS', 'Адрес');

-- =============================================================================
-- ADDRESS (каноническая схема адреса)
-- =============================================================================
INSERT INTO mt_attribute_def VALUES (1900, NULL, 1, 'ADDRESS', 'address', 'Адрес', '*', 1, 'OBJECT', 'OBJECT', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1901, 1900, 1, 'ADDRESS', 'addr_typeCode', 'Тип адреса', 'typeCode', 1, 'IN', 'STRING', 'REGISTRATION', 'addressType', false);
    INSERT INTO mt_attribute_def VALUES (1902, 1900, 1, 'ADDRESS', 'addr_countryCode', 'Код страны', 'countryCode', 2, 'IN', 'STRING', 'RU', 'country2', false);
    INSERT INTO mt_attribute_def VALUES (1903, 1900, 1, 'ADDRESS', 'addr_region', 'Регион', 'region', 3, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1904, 1900, 1, 'ADDRESS', 'addr_city', 'Город', 'city', 4, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1905, 1900, 1, 'ADDRESS', 'addr_street', 'Улица', 'street', 5, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1906, 1900, 1, 'ADDRESS', 'addr_house', 'Дом', 'house', 6, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1907, 1900, 1, 'ADDRESS', 'addr_building', 'Строение', 'building', 7, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1908, 1900, 1, 'ADDRESS', 'addr_flat', 'Квартира', 'flat', 8, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1909, 1900, 1, 'ADDRESS', 'addr_room', 'Комната', 'room', 9, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1910, 1900, 1, 'ADDRESS', 'addr_zipCode', 'Индекс', 'zipCode', 10, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1911, 1900, 1, 'ADDRESS', 'addr_kladrId', 'Код КЛАДР', 'kladrId', 11, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1912, 1900, 1, 'ADDRESS', 'addr_fiasId', 'Код ФИАС', 'fiasId', 12, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1913, 1900, 1, 'ADDRESS', 'addr_addressStr', 'Адресная строка', 'addressStr', 13, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1914, 1900, 1, 'ADDRESS', 'addr_addressStrEn', 'Адресная строка (EN)', 'addressStrEn', 14, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1915, 1900, 1, 'ADDRESS', 'addr_ext_id', 'Внешний id', 'ext_id', 15, 'IN', 'STRING', NULL, NULL, false);

-- =============================================================================
-- DOCUMENT (каноническая схема документа / идентификатора)
-- =============================================================================
INSERT INTO mt_attribute_def VALUES (1920, NULL, 1, 'DOCUMENT', 'document', 'Документ', '*', 1, 'OBJECT', 'OBJECT', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1921, 1920, 1, 'DOCUMENT', 'doc_typeCode', 'Тип документа', 'typeCode', 1, 'IN', 'STRING', NULL, 'identifierType', false);
    INSERT INTO mt_attribute_def VALUES (1922, 1920, 1, 'DOCUMENT', 'doc_serial', 'Серия', 'serial', 2, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1923, 1920, 1, 'DOCUMENT', 'doc_number', 'Номер', 'number', 3, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1924, 1920, 1, 'DOCUMENT', 'doc_dateIssue', 'Дата выдачи', 'dateIssue', 4, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1925, 1920, 1, 'DOCUMENT', 'doc_validUntil', 'Действительно до', 'validUntil', 5, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1926, 1920, 1, 'DOCUMENT', 'doc_whom', 'Кем выдан', 'whom', 6, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1927, 1920, 1, 'DOCUMENT', 'doc_divisionCode', 'Код подразделения', 'divisionCode', 7, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1928, 1920, 1, 'DOCUMENT', 'doc_countryCode', 'Страна выдачи', 'countryCode', 8, 'IN', 'STRING', 'RU', 'country2', false);
    INSERT INTO mt_attribute_def VALUES (1929, 1920, 1, 'DOCUMENT', 'doc_ext_id', 'Внешний id', 'ext_id', 9, 'IN', 'STRING', NULL, NULL, false);

-- =============================================================================
-- PARTY (каноническая схема участника: физлицо / юрлицо / контакты / ссылки на ADDRESS и DOCUMENT)
-- =============================================================================
INSERT INTO mt_attribute_def VALUES (1930, NULL, 1, 'PARTY', 'party', 'Участник договора', '*', 1, 'OBJECT', 'OBJECT', NULL, NULL, false);

    INSERT INTO mt_attribute_def VALUES (1940, 1930, 1, 'PARTY', 'person', 'Физ.лицо', 'person', 10, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1941, 1940, 1, 'PARTY', 'person_lastName', 'Фамилия', 'person.lastName', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1942, 1940, 1, 'PARTY', 'person_firstName', 'Имя', 'person.firstName', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1943, 1940, 1, 'PARTY', 'person_middleName', 'Отчество', 'person.middleName', 3, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1944, 1940, 1, 'PARTY', 'person_fullName', 'Полное ФИО', 'person.fullName', 4, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1945, 1940, 1, 'PARTY', 'person_fullNameEn', 'Полное ФИО (EN)', 'person.fullNameEn', 5, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1946, 1940, 1, 'PARTY', 'person_birthDate', 'Дата рождения', 'person.birthDate', 6, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1947, 1940, 1, 'PARTY', 'person_birthPlace', 'Место рождения', 'person.birthPlace', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1948, 1940, 1, 'PARTY', 'person_citizenship', 'Гражданство', 'person.citizenship', 8, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1949, 1940, 1, 'PARTY', 'person_gender', 'Пол', 'person.gender', 9, 'IN', 'STRING', NULL, 'gender', false);
        INSERT INTO mt_attribute_def VALUES (1950, 1940, 1, 'PARTY', 'person_familyState', 'Семейное положение', 'person.familyState', 10, 'IN', 'STRING', 'SINGLE', 'familyState', false);
        INSERT INTO mt_attribute_def VALUES (1951, 1940, 1, 'PARTY', 'person_isResident', 'Резидент РФ', 'person.isResident', 11, 'IN', 'STRING', 'true', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1952, 1940, 1, 'PARTY', 'person_isPublicOfficial', 'Признак ПДЛ', 'person.isPublicOfficial', 12, 'IN', 'STRING', NULL, 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1953, 1940, 1, 'PARTY', 'person_ext_id', 'Внешний id', 'person.ext_id', 13, 'IN', 'STRING', NULL, NULL, false);

    INSERT INTO mt_attribute_def VALUES (1960, 1930, 1, 'PARTY', 'organization', 'Юр.лицо', 'organization', 12, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1961, 1960, 1, 'PARTY', 'org_country', 'Код страны регистрации', 'organization.country', 1, 'IN', 'STRING', NULL, 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1962, 1960, 1, 'PARTY', 'org_inn', 'ИНН', 'organization.inn', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1963, 1960, 1, 'PARTY', 'org_fullName', 'Полное наименование', 'organization.fullName', 3, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1964, 1960, 1, 'PARTY', 'org_fullNameEn', 'Полное наименование (EN)', 'organization.fullNameEn', 4, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1965, 1960, 1, 'PARTY', 'org_shortName', 'Краткое наименование', 'organization.shortName', 5, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1966, 1960, 1, 'PARTY', 'org_ogrn', 'ОГРН', 'organization.ogrn', 6, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1967, 1960, 1, 'PARTY', 'org_kpp', 'КПП', 'organization.kpp', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1968, 1960, 1, 'PARTY', 'org_okved', 'ОКВЭД', 'organization.okved', 8, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1969, 1960, 1, 'PARTY', 'org_okpo', 'ОКПО', 'organization.okpo', 9, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1970, 1960, 1, 'PARTY', 'org_legalForm', 'ОПФ', 'organization.legalForm', 10, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1971, 1960, 1, 'PARTY', 'org_isResident', 'Резидент РФ', 'organization.isResident', 11, 'IN', 'STRING', 'true', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1972, 1960, 1, 'PARTY', 'org_group', 'Группа', 'organization.group', 12, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1973, 1960, 1, 'PARTY', 'org_ext_id', 'Внешний id', 'organization.ext_id', 13, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1974, 1960, 1, 'PARTY', 'org_nciCode', 'НСИ код', 'organization.nciCode', 14, 'IN', 'STRING', NULL, NULL, false);

    INSERT INTO mt_attribute_def VALUES (1980, 1930, 1, 'PARTY', 'contacts', 'Контакты', 'contacts', 11, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1981, 1980, 1, 'PARTY', 'contacts_phone', 'Телефон', 'contacts.phone', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1982, 1980, 1, 'PARTY', 'contacts_email', 'Email', 'contacts.email', 2, 'IN', 'STRING', NULL, NULL, false);

    -- вложенные ссылки на мастер-документы (состав полей — в ADDRESS / DOCUMENT)
    INSERT INTO mt_attribute_def VALUES (1983, 1930, 1, 'PARTY', 'addresses', 'Адрес', 'addresses[?(@.isPrimary)]', 14, 'OBJECT', 'OBJECT', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1984, 1930, 1, 'PARTY', 'identifiers', 'Документ', 'identifiers[?(@.isPrimary)]', 13, 'OBJECT', 'OBJECT', NULL, NULL, false);

-- master_document_id for PARTY nested ADDRESS/DOCUMENT embeddings
UPDATE mt_attribute_def SET master_document_id = 'ADDRESS'
WHERE id IN (1983);

UPDATE mt_attribute_def SET master_document_id = 'DOCUMENT'
WHERE id IN (1984);

INSERT INTO pt_insurance_company VALUES (112, 1, 'sk', 'SK', 'active', '{}', 'ACTIVE', '2026-04-06 14:59:36.107812', '2026-04-06 14:59:36.107812');
