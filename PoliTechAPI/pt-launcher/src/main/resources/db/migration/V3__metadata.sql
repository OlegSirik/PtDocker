INSERT INTO mt_contract_model (tid, code, name) values(1, 'INSURANCE_CONTRACT', 'Договор страхования');
INSERT INTO mt_contract_model (tid, code, name) values(1, 'PARTY', 'Участник договора');
INSERT INTO mt_contract_model (tid, code, name) values(1, 'DOCUMENT', 'Документ');
INSERT INTO mt_contract_model (tid, code, name) values(1, 'ADDRESS', 'Адрес');

INSERT INTO mt_attribute_def VALUES (1216, NULL, 1, 'INSURANCE_CONTRACT', 'policy', 'Договор страхования', '*', 1, 'OBJECT', 'OBJECT', '', NULL, true);

    INSERT INTO mt_attribute_def VALUES (1224, 1216, 1, 'INSURANCE_CONTRACT', 'pl_productCode', 'Код продукта', 'productCode', 1, 'IN', 'STRING', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1225, 1216, 1, 'INSURANCE_CONTRACT', 'pl_productName', 'Название продукта', 'productName', 2, 'VAR', 'STRING', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1222, 1216, 1, 'INSURANCE_CONTRACT', 'pl_policyNumber', 'Номер договора', 'policyNumber', 5, 'VAR', 'STRING', '', NULL, true);

    INSERT INTO mt_attribute_def VALUES (1221, 1216, 1, 'INSURANCE_CONTRACT', 'pl_issueDate', 'Дата выпуска договора', 'issueDate', 10, 'IN', 'STRING', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1226, 1216, 1, 'INSURANCE_CONTRACT', 'pl_startDate', 'Дата начала действия договора', 'startDate', 23, 'IN', 'STRING', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1220, 1216, 1, 'INSURANCE_CONTRACT', 'pl_endDate', 'Дата окончания договора', 'endDate', 29, 'IN', 'STRING', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1227, 1216, 1, 'INSURANCE_CONTRACT', 'pl_TermDays', 'Срок полиса в днях', 'termDays', 144, 'MAGIC', 'NUMBER', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1228, 1216, 1, 'INSURANCE_CONTRACT', 'pl_TermMonths', 'Срок полиса в месяцах', 'termMonths', 143, 'MAGIC', 'NUMBER', NULL, NULL, true);

    INSERT INTO mt_attribute_def VALUES (1223, 1216, 1, 'INSURANCE_CONTRACT', 'pl_premium', 'Премия по договору', 'premium', 32, 'VAR', 'NUMBER', '', NULL, true);

    INSERT INTO mt_attribute_def VALUES (1433, 1216, 1, 'INSURANCE_CONTRACT', 'pl_installmentType', 'Периодичность оплаты', 'installmentType', 10, 'IN', 'STRING', '', 'installmentType', true);

    INSERT INTO mt_attribute_def VALUES (1434, 1216, 1, 'INSURANCE_CONTRACT', 'pl_premiumCur', 'Премия в валюте договора (не рубли )', 'premiumCur', 20, 'VAR', 'NUMBER', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1435, 1216, 1, 'INSURANCE_CONTRACT', 'pl_currencyCode', 'Валюта договора', 'currencyCode', 0, 'IN', 'STRING', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1436, 1216, 1, 'INSURANCE_CONTRACT', 'pl_currencyRate', 'Курс на дату расчета премии', 'currencyRate', 25, 'VAR', 'NUMBER', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1432, 1216, 1, 'INSURANCE_CONTRACT', 'pl_paymentDate', 'Дата оплаты', 'paymentDate', 125, 'IN', 'STRING', '', NULL, true);

INSERT INTO mt_attribute_def VALUES (1219, 1216, 1, 'INSURANCE_CONTRACT', 'insurer', 'Страховщик', 'insurer', 200, 'OBJECT', 'OBJECT', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1527, 1219, 1, 'INSURANCE_CONTRACT', 'ic_representative', 'Представитель, кто подписывает', 'insurer.contractRepresentative', 10, 'VAR', 'STRING', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1528, 1219, 1, 'INSURANCE_CONTRACT', 'ic_name', 'название СК', 'insurer.name', 2, 'VAR', 'STRING', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1529, 1219, 1, 'INSURANCE_CONTRACT', 'ic_code', 'код СК', 'insurer.code', 1, 'VAR', 'STRING', '', NULL, true);
    INSERT INTO mt_attribute_def VALUES (1745, 1219, 1, 'INSURANCE_CONTRACT', 'ic_displayName', 'Строка для страхового договора', 'insurer.contractText', 12, 'VAR', 'STRING', '', NULL, true);

INSERT INTO mt_attribute_def VALUES (1230, 1216, 1, 'INSURANCE_CONTRACT', 'commission', 'Агентская комиссия', 'commission', 10, 'OBJECT', 'OBJECT', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1251, 1230, 1, 'INSURANCE_CONTRACT', 'pl_commission', 'Комиссия по договору', 'commission.commissionAmount', 2, 'VAR', 'NUMBER', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1252, 1230, 1, 'INSURANCE_CONTRACT', 'pl_commRate', 'Процент кв по договору', 'commission.appliedCommissionRate', 1, 'VAR', 'NUMBER', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1525, 1230, 1, 'INSURANCE_CONTRACT', 'pl_reqCommDiscount', 'Запрошенная скидка за счет комиссии', 'commission.requestedCommissionDiscount', 3, 'IN', 'NUMBER', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1526, 1230, 1, 'INSURANCE_CONTRACT', 'pl_reqCommRate', 'Запрошенный размер комиссии', 'commission.requestedCommissionRate', 4, 'IN', 'NUMBER', NULL, NULL, true);
    INSERT INTO mt_attribute_def VALUES (1217, 1230, 1, 'INSURANCE_CONTRACT', 'gross_up_factor', 'Gross_up_factor 1/(1-kv)', 'grossUpFactor', 138, 'MAGIC', 'NUMBER', NULL, NULL, false);

INSERT INTO mt_attribute_def VALUES (1229, 1216, 1, 'INSURANCE_CONTRACT', 'policyHolder', 'Страхователь', 'policyHolder', 300, 'OBJECT', 'OBJECT', '', NULL, false);
    INSERT INTO mt_attribute_def VALUES (1246, 1229, 1, 'INSURANCE_CONTRACT', 'ph_addresses', 'Адрес', 'policyHolder.addresses[?(@.isPrimary)]', 14, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1377, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_addressStr', 'Ph.адрес.адресная строка', 'policyHolder.addresses[?(@.isPrimary)].addressStr', 98, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1378, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_addressStrEn', 'Ph.адрес.адресная строка англ', 'policyHolder.addresses[?(@.isPrimary)].addressStrEn', 99, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1379, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_building', 'Ph.адрес.строение', 'policyHolder.addresses[?(@.isPrimary)].building', 86, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1380, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_city', 'Ph.адрес.город', 'policyHolder.addresses[?(@.isPrimary)].city', 79, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1381, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_countryCode', 'Ph.адрес.код страны', 'policyHolder.addresses[?(@.isPrimary)].countryCode', 76, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1382, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_ext_id', 'Ph.адрес.внешний id', 'policyHolder.addresses[?(@.isPrimary)].ext_id', 101, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1383, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_fiasId', 'Ph.адрес.код фиас', 'policyHolder.addresses[?(@.isPrimary)].fiasId', 95, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1384, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_flat', 'Ph.адрес.квартира', 'policyHolder.addresses[?(@.isPrimary)].flat', 87, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1385, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_house', 'Ph.адрес.дом', 'policyHolder.addresses[?(@.isPrimary)].house', 83, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1386, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_kladrId', 'Ph.адрес.код кладр', 'policyHolder.addresses[?(@.isPrimary)].kladrId', 93, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1387, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_region', 'Ph.адрес.регион', 'policyHolder.addresses[?(@.isPrimary)].region', 77, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1388, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_room', 'Ph.адрес.комната', 'policyHolder.addresses[?(@.isPrimary)].room', 89, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1389, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_street', 'Ph.адрес.улица', 'policyHolder.addresses[?(@.isPrimary)].street', 81, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1390, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_typeCode', 'Ph.адрес.тип адреса', 'policyHolder.addresses[?(@.isPrimary)].typeCode', 74, 'IN', 'STRING', 'REGISTRATION', 'addressType', false);
        INSERT INTO mt_attribute_def VALUES (1391, 1246, 1, 'INSURANCE_CONTRACT', 'ph_addr_zipCode', 'Ph.адрес.индекс', 'policyHolder.addresses[?(@.isPrimary)].zipCode', 92, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1247, 1229, 1, 'INSURANCE_CONTRACT', 'ph_contacts', 'Контакты', 'policyHolder.contacts', 11, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1392, 1247, 1, 'INSURANCE_CONTRACT', 'ph_email', 'Страхователь.email', 'policyHolder.contacts.email', 52, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1393, 1247, 1, 'INSURANCE_CONTRACT', 'ph_phone', 'Страхователь.телефон', 'policyHolder.contacts.phone', 49, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1248, 1229, 1, 'INSURANCE_CONTRACT', 'ph_identifiers', 'Документ', 'policyHolder.identifiers[?(@.isPrimary)]', 13, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1394, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_countryCode', 'Ph.документ.страна выдачи документа', 'policyHolder.identifiers[?(@.isPrimary)].countryCode', 72, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1395, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_dateIssue', 'Ph.документ.дата выдачи', 'policyHolder.identifiers[?(@.isPrimary)].dateIssue', 61, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1396, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_divisionCode', 'Ph.документ.код подразделения', 'policyHolder.identifiers[?(@.isPrimary)].divisionCode', 67, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1397, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_ext_id', 'Ph.документ.внешний id', 'policyHolder.identifiers[?(@.isPrimary)].ext_id', 70, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1398, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_number', 'Ph.документ.номер документа', 'policyHolder.identifiers[?(@.isPrimary)].number', 60, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1399, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_serial', 'Ph.документ.серия документа', 'policyHolder.identifiers[?(@.isPrimary)].serial', 57, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1400, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_typeCode', 'Ph.документ.код типа документа', 'policyHolder.identifiers[?(@.isPrimary)].typeCode', 55, 'IN', 'STRING', NULL, 'identifierType', false);
        INSERT INTO mt_attribute_def VALUES (1401, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_validUntil', 'Ph.документ.действительно до', 'policyHolder.identifiers[?(@.isPrimary)].validUntil', 64, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1402, 1248, 1, 'INSURANCE_CONTRACT', 'ph_doc_whom', 'Ph.документ.кем выдан', 'policyHolder.identifiers[?(@.isPrimary)].whom', 65, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1249, 1229, 1, 'INSURANCE_CONTRACT', 'ph_organization', 'Юр.лицо', 'policyHolder.organization', 12, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1403, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_bic', 'Страхователь.бик', 'policyHolder.organization.bic', 44, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1404, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_country', 'Страхователь.код страны регистрации', 'policyHolder.organization.country', 35, 'IN', 'STRING', NULL, 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1405, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_ext_id', 'Страхователь.внешний id (юрик)', 'policyHolder.organization.ext_id', 47, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1406, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_fullName', 'Страхователь.полное наименование юр.лица', 'policyHolder.organization.fullName', 37, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1407, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_fullNameEn', 'Страхователь.полное наименование  юр.лица англ', 'policyHolder.organization.fullNameEn', 38, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1408, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_group', 'Страхователь.gруппа страхователя юл', 'policyHolder.organization.group', 46, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1409, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_inn', 'Страхователь.инн юр.лица', 'policyHolder.organization.inn', 36, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1410, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_isResident', 'Страхователь.резидент рф юр.лица', 'policyHolder.organization.isResident', 45, 'IN', 'STRING', 'true', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1411, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_kpp', 'Страхователь.кпп', 'policyHolder.organization.kpp', 41, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1412, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_legalForm', 'Страхователь.организационно-правовая форма', 'policyHolder.organization.legalForm', 40, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1413, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_nciCode', 'Страхователь.нси код', 'policyHolder.organization.nciCode', 48, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1414, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_ogrn', 'Страхователь.огрн', 'policyHolder.organization.ogrn', 42, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1415, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_okpo', 'Страхователь.окпо', 'policyHolder.organization.okpo', 43, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1416, 1249, 1, 'INSURANCE_CONTRACT', 'ph_org_shortName', 'Страхователь.краткое наименование юр.лица', 'policyHolder.organization.shortName', 39, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1250, 1229, 1, 'INSURANCE_CONTRACT', 'ph_person', 'Физ.лицо', 'policyHolder.person', 10, 'OBJECT', 'OBJECT', '', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1417, 1250, 1, 'INSURANCE_CONTRACT', 'ph_age_end', 'Страхователь.возраст на дату окончания договора', 'policyHolder.person.ageEnd', 141, 'MAGIC', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1418, 1250, 1, 'INSURANCE_CONTRACT', 'ph_age_issue', 'Страхователь.возраст на дату выпуска договора', 'policyHolder.person.ageIssue', 142, 'MAGIC', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1419, 1250, 1, 'INSURANCE_CONTRACT', 'ph_birthDate', 'Страхователь.дата рождения', 'policyHolder.person.birthDate', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1420, 1250, 1, 'INSURANCE_CONTRACT', 'ph_birthPlace', 'Страхователь.место рождения', 'policyHolder.person.birthPlace', 13, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1421, 1250, 1, 'INSURANCE_CONTRACT', 'ph_citizenship', 'Страхователь.гражданство', 'policyHolder.person.citizenship', 16, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1422, 1250, 1, 'INSURANCE_CONTRACT', 'ph_ext_id', 'Страхователь.внешний id', 'policyHolder.person.ext_id', 31, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1423, 1250, 1, 'INSURANCE_CONTRACT', 'ph_familyState', 'Страхователь.семейное положение', 'policyHolder.person.familyState', 20, 'IN', 'STRING', 'SINGLE', 'familyState', false);
        INSERT INTO mt_attribute_def VALUES (1424, 1250, 1, 'INSURANCE_CONTRACT', 'ph_firstName', 'Страхователь.имя', 'policyHolder.person.firstName', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1425, 1250, 1, 'INSURANCE_CONTRACT', 'ph_fullName', 'Страхователь.полное фио', 'policyHolder.person.fullName', 9, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1426, 1250, 1, 'INSURANCE_CONTRACT', 'ph_fullNameEn', 'Страхователь.полное фио англ', 'policyHolder.person.fullNameEn', 12, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1427, 1250, 1, 'INSURANCE_CONTRACT', 'ph_gender', 'Пол', 'policyHolder.person.gender', 18, 'IN', 'STRING', '', 'gender', false);
        INSERT INTO mt_attribute_def VALUES (1428, 1250, 1, 'INSURANCE_CONTRACT', 'ph_isPublicOfficial', 'Страхователь.признак пдл', 'policyHolder.person.isPublicOfficial', 26, 'IN', 'STRING', '', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1429, 1250, 1, 'INSURANCE_CONTRACT', 'ph_isResident', 'Страхователь.резидент рф', 'policyHolder.person.isResident', 28, 'IN', 'STRING', 'true', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1430, 1250, 1, 'INSURANCE_CONTRACT', 'ph_lastName', 'Страхователь.фамилия', 'policyHolder.person.lastName', 3, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1431, 1250, 1, 'INSURANCE_CONTRACT', 'ph_middleName', 'Страхователь.отчество', 'policyHolder.person.middleName', 5, 'IN', 'STRING', NULL, NULL, false);

INSERT INTO mt_attribute_def VALUES (1218, 1216, 1, 'INSURANCE_CONTRACT', 'insuredObject', 'Объект страхования', 'insuredObjects[0]', 400, 'OBJECT', 'OBJECT', '', NULL, false);
    INSERT INTO mt_attribute_def VALUES (1236, 1218, 1, 'INSURANCE_CONTRACT', 'io_packageCode', 'Код пакета', 'insuredObjects[0].packageCode', 1, 'IN', 'STRING', '0', NULL, false);
    INSERT INTO mt_attribute_def VALUES (1240, 1218, 1, 'INSURANCE_CONTRACT', 'io_sumInsured', 'Страховая сумма объекта страхования', 'insuredObjects[0].sumInsured', 10, 'IN', 'NUMBER', '100000', NULL, false);

    -- Vehicle / Vehicle Model / Vehicle Document (бывший V13)
    INSERT INTO mt_attribute_def VALUES (1800, 1218, 1, 'INSURANCE_CONTRACT', 'io_vehicle', 'Транспортное средство', 'insuredObjects[0].vehicle', 30, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1801, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_vin', 'VIN', 'insuredObjects[0].vehicle.vin', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1802, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_bodyNumber', 'Номер кузова', 'insuredObjects[0].vehicle.bodyNumber', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1803, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_chassisNumber', 'Номер шасси', 'insuredObjects[0].vehicle.chassisNumber', 3, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1804, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_usedSince', 'Дата начала эксплуатации', 'insuredObjects[0].vehicle.usedSince', 4, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1805, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_mileage', 'Пробег', 'insuredObjects[0].vehicle.mileage', 5, 'IN', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1806, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_cost', 'Стоимость транспортного средства', 'insuredObjects[0].vehicle.cost', 6, 'IN', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1807, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_manufactureDate', 'Дата выпуска', 'insuredObjects[0].vehicle.manufactureDate', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1808, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_isRegistered', 'Признак регистрации', 'insuredObjects[0].vehicle.isRegistered', 8, 'IN', 'STRING', NULL, 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1809, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_categoryCode', 'Категория транспортного средства', 'insuredObjects[0].vehicle.categoryCode', 9, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1810, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_typeCode', 'Тип транспортного средства', 'insuredObjects[0].vehicle.typeCode', 10, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1811, 1800, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model', 'Модель ТС', 'insuredObjects[0].vehicle.model', 20, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1812, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_brand', 'Марка', 'insuredObjects[0].vehicle.model.brand', 1, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1813, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_model', 'Модель', 'insuredObjects[0].vehicle.model.model', 2, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1814, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_horsePower', 'Мощность', 'insuredObjects[0].vehicle.model.horsePower', 3, 'IN', 'NUMBER', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1815, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_engineTypeCode', 'Тип двигателя', 'insuredObjects[0].vehicle.model.engineTypeCode', 4, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1816, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_engineVolume', 'Объём двигателя', 'insuredObjects[0].vehicle.model.engineVolume', 5, 'IN', 'NUMBER', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1817, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_doors', 'Количество дверей', 'insuredObjects[0].vehicle.model.doors', 6, 'IN', 'NUMBER', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1818, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_bodyTypeCode', 'Тип кузова', 'insuredObjects[0].vehicle.model.bodyTypeCode', 7, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1819, 1811, 1, 'INSURANCE_CONTRACT', 'io_vehicle_model_gearTypeCode', 'Тип коробки передач', 'insuredObjects[0].vehicle.model.gearTypeCode', 8, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1820, 1218, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument', 'Документ ТС', 'insuredObjects[0].vehicleDocument', 31, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1821, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_typeCode', 'Тип документа', 'insuredObjects[0].vehicleDocument.typeCode', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1822, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_serial', 'Серия', 'insuredObjects[0].vehicleDocument.serial', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1823, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_number', 'Номер', 'insuredObjects[0].vehicleDocument.number', 3, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1824, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_dateIssue', 'Дата выдачи', 'insuredObjects[0].vehicleDocument.dateIssue', 4, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1825, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_whom', 'Кем выдан', 'insuredObjects[0].vehicleDocument.whom', 5, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1826, 1820, 1, 'INSURANCE_CONTRACT', 'io_vehicleDocument_countryCode', 'Страна выдачи', 'insuredObjects[0].vehicleDocument.countryCode', 6, 'IN', 'STRING', 'RU', 'country2', false);

    INSERT INTO mt_attribute_def VALUES (1231, 1218, 1, 'INSURANCE_CONTRACT', 'io_address', 'Адрес основной', 'insuredObjects[0].addresses[?(@.isPrimary)]', 24, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1253, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_addressStr', 'Io.адрес.адресная строка', 'insuredObjects[0].addresses[?(@.isPrimary)].addressStr', 97, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1254, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_addressStrEn', 'Io.адрес.адресная строка англ', 'insuredObjects[0].addresses[?(@.isPrimary)].addressStrEn', 100, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1255, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_building', 'Io.адрес.строение', 'insuredObjects[0].addresses[?(@.isPrimary)].building', 85, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1256, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_city', 'Io.адрес.город', 'insuredObjects[0].addresses[?(@.isPrimary)].city', 80, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1257, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_countryCode', 'Io.адрес.код страны', 'insuredObjects[0].addresses[?(@.isPrimary)].countryCode', 75, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1258, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_ext_id', 'Io.адрес.внешний id', 'insuredObjects[0].addresses[?(@.isPrimary)].ext_id', 102, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1259, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_fiasId', 'Io.адрес.код фиас', 'insuredObjects[0].addresses[?(@.isPrimary)].fiasId', 96, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1260, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_flat', 'Io.адрес.квартира', 'insuredObjects[0].addresses[?(@.isPrimary)].flat', 88, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1261, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_house', 'Io.адрес.дом', 'insuredObjects[0].addresses[?(@.isPrimary)].house', 84, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1262, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_kladrId', 'Io.адрес.код кладр', 'insuredObjects[0].addresses[?(@.isPrimary)].kladrId', 94, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1263, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_region', 'Io.адрес.регион', 'insuredObjects[0].addresses[?(@.isPrimary)].region', 78, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1264, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_room', 'Io.адрес.комната', 'insuredObjects[0].addresses[?(@.isPrimary)].room', 90, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1265, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_street', 'Io.адрес.улица', 'insuredObjects[0].addresses[?(@.isPrimary)].street', 82, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1266, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_typeCode', 'Io.адрес.тип адреса', 'insuredObjects[0].addresses[?(@.isPrimary)].typeCode', 73, 'IN', 'STRING', 'REGISTRATION', 'addressType', false);
        INSERT INTO mt_attribute_def VALUES (1267, 1231, 1, 'INSURANCE_CONTRACT', 'io_addr_zipCode', 'Io.адрес.индекс', 'insuredObjects[0].addresses[?(@.isPrimary)].zipCode', 91, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1232, 1218, 1, 'INSURANCE_CONTRACT', 'io_contacts', 'Контакты', 'insuredObjects[0].contacts', 21, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1268, 1232, 1, 'INSURANCE_CONTRACT', 'io_email', 'Застрахованный.email', 'insuredObjects[0].contacts.email', 51, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1269, 1232, 1, 'INSURANCE_CONTRACT', 'io_phone', 'Застрахованный.телефон', 'insuredObjects[0].contacts.phone', 50, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1233, 1218, 1, 'INSURANCE_CONTRACT', 'io_device', 'Электронное устройство', 'insuredObjects[0].device', 25, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1270, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_countryCode', 'Застрахованное ус-во. код страны', 'insuredObjects[0].device.countryCode', 118, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1271, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_devicePrice', 'Застрахованное ус-во. цена', 'insuredObjects[0].device.devicePrice', 119, 'IN', 'NUMBER', '10000', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1272, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_imei', 'Застрахованное ус-во. imei', 'insuredObjects[0].device.imei', 115, 'IN', 'STRING', '1234567890', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1273, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_licenseKey', 'Застрахованное ус-во. ключ лицензии', 'insuredObjects[0].device.licenseKey', 114, 'IN', 'STRING', '1234567890', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1274, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_model', 'Застрахованное ус-во. модель', 'insuredObjects[0].device.model', 110, 'IN', 'STRING', 'Galaxy S21', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1275, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_name', 'Застрахованное ус-во. название', 'insuredObjects[0].device.deviceName', 103, 'IN', 'STRING', 'Телефон', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1276, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_osName', 'Застрахованное ус-во. название ос', 'insuredObjects[0].device.osName', 117, 'IN', 'STRING', 'Android', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1277, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_osVersion', 'Застрахованное ус-во. версия ос', 'insuredObjects[0].device.osVersion', 116, 'IN', 'STRING', '10', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1278, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_serialNr', 'Застрахованное ус-во. серийный номер', 'insuredObjects[0].device.serialNr', 112, 'IN', 'STRING', '1234567890', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1279, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_tradeMark', 'Застрахованное ус-во. торговая марка', 'insuredObjects[0].device.tradeMark', 108, 'IN', 'STRING', 'Samsung', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1280, 1233, 1, 'INSURANCE_CONTRACT', 'io_device_typeCode', 'Застрахованное ус-во. код типа', 'insuredObjects[0].device.deviceTypeCode', 106, 'IN', 'STRING', 'PHONE', 'deviceType', false);
    INSERT INTO mt_attribute_def VALUES (1234, 1218, 1, 'INSURANCE_CONTRACT', 'io_identifier', 'Документ основной', 'insuredObjects[0].identifiers[?(@.isPrimary)]', 23, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1281, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_countryCode', 'io.документ.страна выдачи документа', 'insuredObjects[0].identifiers[?(@.isPrimary)].countryCode', 72, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1282, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_dateIssue', 'io.документ.дата выдачи', 'insuredObjects[0].identifiers[?(@.isPrimary)].dateIssue', 61, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1283, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_divisionCode', 'io.документ.код подразделения', 'insuredObjects[0].identifiers[?(@.isPrimary)].divisionCode', 67, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1284, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_ext_id', 'io.документ.внешний id', 'insuredObjects[0].identifiers[?(@.isPrimary)].ext_id', 70, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1285, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_number', 'io.документ.номер документа', 'insuredObjects[0].identifiers[?(@.isPrimary)].number', 60, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1286, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_serial', 'io.документ.серия документа', 'insuredObjects[0].identifiers[?(@.isPrimary)].serial', 57, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1287, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_typeCode', 'io.документ.код типа документа', 'insuredObjects[0].identifiers[?(@.isPrimary)].typeCode', 55, 'IN', 'STRING', NULL, 'identifierType', false);
        INSERT INTO mt_attribute_def VALUES (1288, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_validUntil', 'io.документ.действительно до', 'insuredObjects[0].identifiers[?(@.isPrimary)].validUntil', 64, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1289, 1234, 1, 'INSURANCE_CONTRACT', 'io_doc_whom', 'io.документ.кем выдан', 'insuredObjects[0].identifiers[?(@.isPrimary)].whom', 65, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1235, 1218, 1, 'INSURANCE_CONTRACT', 'io_organization', 'Юр.лицо', 'insuredObjects[0].organization', 22, 'OBJECT', 'OBJECT', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1237, 1218, 1, 'INSURANCE_CONTRACT', 'io_person', 'Физ.лицо', 'insuredObjects[0].person', 20, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1290, 1237, 1, 'INSURANCE_CONTRACT', 'io_age_end', 'Возраст застрахованного на дату окончания полиса', 'insuredObjects[0].person.ageEnd', 140, 'MAGIC', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1291, 1237, 1, 'INSURANCE_CONTRACT', 'io_age_issue', 'Возраст застрахованного на дату выпуска полиса', 'insuredObjects[0].person.ageIssue', 139, 'MAGIC', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1292, 1237, 1, 'INSURANCE_CONTRACT', 'io_birthDate', 'Застрахованный.дата рождения', 'insuredObjects[0].person.birthDate', 8, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1293, 1237, 1, 'INSURANCE_CONTRACT', 'io_birthPlace', 'Застрахованный.место рождения', 'insuredObjects[0].person.birthPlace', 14, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1294, 1237, 1, 'INSURANCE_CONTRACT', 'io_citizenship', 'Застрахованный.гражданство', 'insuredObjects[0].person.citizenship', 15, 'IN', 'STRING', 'RU', 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1295, 1237, 1, 'INSURANCE_CONTRACT', 'io_ext_id', 'Застрахованный.внешний id', 'insuredObjects[0].person.ext_id', 33, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1296, 1237, 1, 'INSURANCE_CONTRACT', 'io_familyState', 'Застрахованный.семейное положение', 'insuredObjects[0].person.familyState', 21, 'IN', 'STRING', 'SINGLE', 'familyState', false);
        INSERT INTO mt_attribute_def VALUES (1297, 1237, 1, 'INSURANCE_CONTRACT', 'io_firstName', 'Застрахованный.имя', 'insuredObjects[0].person.firstName', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1298, 1237, 1, 'INSURANCE_CONTRACT', 'io_fullName', 'Застрахованный.полное фио', 'insuredObjects[0].person.fullName', 10, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1299, 1237, 1, 'INSURANCE_CONTRACT', 'io_fullNameEn', 'Застрахованный.полное фио англ', 'insuredObjects[0].person.fullNameEn', 11, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1300, 1237, 1, 'INSURANCE_CONTRACT', 'io_gender', 'Застрахованный.пол', 'insuredObjects[0].person.gender', 17, 'IN', 'STRING', NULL, 'gender', false);
        INSERT INTO mt_attribute_def VALUES (1301, 1237, 1, 'INSURANCE_CONTRACT', 'io_isPublicOfficial', 'Застрахованный.признак пдл', 'insuredObjects[0].person.isPublicOfficial', 25, 'IN', 'STRING', NULL, 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1302, 1237, 1, 'INSURANCE_CONTRACT', 'io_isResident', 'Застрахованный.резидент рф', 'insuredObjects[0].person.isResident', 27, 'IN', 'STRING', 'true', 'yesNo', false);
        INSERT INTO mt_attribute_def VALUES (1303, 1237, 1, 'INSURANCE_CONTRACT', 'io_lastName', 'Застрахованный.фамилия', 'insuredObjects[0].person.lastName', 4, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1304, 1237, 1, 'INSURANCE_CONTRACT', 'io_middleName', 'Застрахованный.отчество', 'insuredObjects[0].person.middleName', 6, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1238, 1218, 1, 'INSURANCE_CONTRACT', 'io_property', 'Недвижимость', 'insuredObjects[0].property', 26, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1305, 1238, 1, 'INSURANCE_CONTRACT', 'io_buildingArea', 'Имущество.площадь здания', 'insuredObjects[0].property.buildingArea', 127, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1306, 1238, 1, 'INSURANCE_CONTRACT', 'io_buildingValue', 'Имущество.стоимость здания', 'insuredObjects[0].property.buildingValue', 129, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1307, 1238, 1, 'INSURANCE_CONTRACT', 'io_cadastrNr', 'Имущество.кадастровый номер', 'insuredObjects[0].property.cadastrNr', 120, 'IN', 'STRING', '77:07:0018002:2590', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1308, 1238, 1, 'INSURANCE_CONTRACT', 'io_ceilingMaterial', 'Имущество.материал перекрытий', 'insuredObjects[0].property.ceilingMaterial', 123, 'IN', 'STRING', 'Смешанные', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1309, 1238, 1, 'INSURANCE_CONTRACT', 'io_ceilingMaterialOther', 'Имущество.материал перекрытий другой', 'insuredObjects[0].property.ceilingMaterialOther', 124, 'IN', 'STRING', 'Смешанные', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1310, 1238, 1, 'INSURANCE_CONTRACT', 'io_commissioningDate', 'Имущество.дата ввода в эксплуатацию', 'insuredObjects[0].property.commissioningDate', 135, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1311, 1238, 1, 'INSURANCE_CONTRACT', 'io_constructionYear', 'Имущество.год постройки', 'insuredObjects[0].property.constructionYear', 125, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1312, 1238, 1, 'INSURANCE_CONTRACT', 'io_floor', 'Имущество.этаж', 'insuredObjects[0].property.floor', 136, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1313, 1238, 1, 'INSURANCE_CONTRACT', 'io_isNewBuilding', 'Имущество.новостройка', 'insuredObjects[0].property.isNewBuilding', 133, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1314, 1238, 1, 'INSURANCE_CONTRACT', 'io_landArea', 'Имущество.площадь участка', 'insuredObjects[0].property.landArea', 128, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1315, 1238, 1, 'INSURANCE_CONTRACT', 'io_numberOfFloors', 'Имущество.количество этажей', 'insuredObjects[0].property.numberOfFloors', 131, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1316, 1238, 1, 'INSURANCE_CONTRACT', 'io_propertyLocation', 'Имущество.расположение имущества', 'insuredObjects[0].property.propertyLocation', 132, 'IN', 'STRING', 'В многоквартирном доме', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1317, 1238, 1, 'INSURANCE_CONTRACT', 'io_propertyTypeCode', 'Имущество.тип имущества код', 'insuredObjects[0].property.propertyType.code', 104, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1318, 1238, 1, 'INSURANCE_CONTRACT', 'io_propertyValue', 'Имущество.стоимость имущества', 'insuredObjects[0].property.propertyValue', 134, 'IN', 'NUMBER', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1319, 1238, 1, 'INSURANCE_CONTRACT', 'io_repairYear', 'Имущество.год ремонта', 'insuredObjects[0].property.repairYear', 126, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1320, 1238, 1, 'INSURANCE_CONTRACT', 'io_wallsMaterial', 'Имущество.материал стен', 'insuredObjects[0].property.wallsMaterial', 121, 'IN', 'STRING', 'Каменные, кирпичные', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1321, 1238, 1, 'INSURANCE_CONTRACT', 'io_wallsMaterialOther', 'Имущество.материал стен другой', 'insuredObjects[0].property.wallsMaterialOther', 122, 'IN', 'STRING', 'Каменные, кирпичные', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1322, 1238, 1, 'INSURANCE_CONTRACT', 'io_wearCoefficient', 'Имущество.коэффициент износа', 'insuredObjects[0].property.wearCoefficient', 130, 'IN', 'NUMBER', '0', NULL, false);
    INSERT INTO mt_attribute_def VALUES (1239, 1218, 1, 'INSURANCE_CONTRACT', 'io_riskFactors', 'Доп. риски', 'insuredObjects[0].riskFactors', 28, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1323, 1239, 1, 'INSURANCE_CONTRACT', 'rf_profSport', 'Профессиональный спорт', 'insuredObjects[0].riskFactors.profSport', 150, 'IN', 'STRING', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1324, 1239, 1, 'INSURANCE_CONTRACT', 'rf_sport1', 'Доп.риск спорт #1', 'insuredObjects[0].riskFactors.sport1', 145, 'IN', 'STRING', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1325, 1239, 1, 'INSURANCE_CONTRACT', 'rf_sport2', 'Доп.риск спорт #2', 'insuredObjects[0].riskFactors.sport2', 146, 'IN', 'STRING', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1326, 1239, 1, 'INSURANCE_CONTRACT', 'rf_sport3', 'Доп.риск спорт #3', 'insuredObjects[0].riskFactors.sport3', 147, 'IN', 'STRING', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1327, 1239, 1, 'INSURANCE_CONTRACT', 'rf_sport4', 'Доп.риск спорт #4', 'insuredObjects[0].riskFactors.sport4', 148, 'IN', 'STRING', '0', NULL, false);
        INSERT INTO mt_attribute_def VALUES (1328, 1239, 1, 'INSURANCE_CONTRACT', 'rf_sport5', 'Доп.риск спорт #5', 'insuredObjects[0].riskFactors.sport5', 149, 'IN', 'STRING', '0', NULL, false);
    INSERT INTO mt_attribute_def VALUES (1241, 1218, 1, 'INSURANCE_CONTRACT', 'io_travelSegments', 'Сегмент авиаперевозки', 'insuredObjects[0].travelSegments', 27, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1329, 1241, 1, 'INSURANCE_CONTRACT', 'io_arrivalCity', 'Город прилета', 'insuredObjects[0].travelSegments[*].arrivalCity', 113, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1330, 1241, 1, 'INSURANCE_CONTRACT', 'io_departureCity', 'Город вылета', 'insuredObjects[0].travelSegments[*].departureCity', 111, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1331, 1241, 1, 'INSURANCE_CONTRACT', 'io_departureDate', 'Дата вылета', 'insuredObjects[0].travelSegments[*].departureDate', 107, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1332, 1241, 1, 'INSURANCE_CONTRACT', 'io_departureTime', 'Время вылета', 'insuredObjects[0].travelSegments[*].departureTime', 109, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1333, 1241, 1, 'INSURANCE_CONTRACT', 'io_legs', 'Количество перелетов', 'insuredObjects[0].travelSegments[*].count()', 56, 'IN', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1334, 1241, 1, 'INSURANCE_CONTRACT', 'io_ticketNr', 'Номер билета', 'insuredObjects[0].travelSegments[*].ticketNr', 105, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1335, 1241, 1, 'INSURANCE_CONTRACT', 'io_ticketPrice', 'Стоимость билета', 'insuredObjects[0].travelSegments[*].ticketPrice.sum()', 53, 'IN', 'NUMBER', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1517, 1241, 1, 'INSURANCE_CONTRACT', 'io_flightNr', 'Номер рейса', 'insuredObjects[0].travelSegments[*].flightNr', 201, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1518, 1241, 1, 'INSURANCE_CONTRACT', 'io_departureAirportIATA', 'Аэропорт вылета IATA', 'insuredObjects[0].travelSegments[*].departureAirportIATA', 202, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1519, 1241, 1, 'INSURANCE_CONTRACT', 'io_departureAirportICAO', 'Аэропорт вылета ICAO"', 'insuredObjects[0].travelSegments[*].departureAirportICAO', 203, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1520, 1241, 1, 'INSURANCE_CONTRACT', 'io_arrivalAirportIATA', 'Аэропорт прилета IATA', 'insuredObjects[0].travelSegments[*].arrivalAirportIATA', 204, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1521, 1241, 1, 'INSURANCE_CONTRACT', 'io_arrivalAirportICAO', 'Аэропорт прилета ICAO', 'insuredObjects[0].travelSegments[*].arrivalAirportICAO', 205, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1523, 1241, 1, 'INSURANCE_CONTRACT', 'io_travelRoutes', 'таблица вылет-прилет', 'insuredObjects[0].travelRoutes', 206, 'MAGIC', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1524, 1241, 1, 'INSURANCE_CONTRACT', 'io_travelTimetable', 'таблица - время вылета - прилета', 'insuredObjects[0].travelTimetable', 207, 'MAGIC', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1625, 1218, 1, 'INSURANCE_CONTRACT', 'io_cargo', 'Груз', 'insuredObjects[0].cargo', 131, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1626, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_cargoType', 'Наименование груза', 'insuredObjects[0].cargo.cargoType', 1, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1627, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_cargoTypeEn', 'Наименование груза (EN)', 'insuredObjects[0].cargo.cargoTypeEn', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1628, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_cargoCategory', 'Категория груза', 'insuredObjects[0].cargo.cargoCategory', 3, 'IN', 'STRING', NULL, 'cargoCategory', false);
        INSERT INTO mt_attribute_def VALUES (1629, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_cargoCondition', 'Состояние груза', 'insuredObjects[0].cargo.cargoCondition', 4, 'IN', 'STRING', NULL, 'cargoCondition', false);
        INSERT INTO mt_attribute_def VALUES (1630, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_weight', 'Масса груза', 'insuredObjects[0].cargo.weight', 5, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1631, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_quantity', 'Количество мест', 'insuredObjects[0].cargo.quantity', 6, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1632, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_packaging', 'Упаковка', 'insuredObjects[0].cargo.packaging', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1633, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_packagingEn', 'Упаковка (EN)', 'insuredObjects[0].cargo.packagingEn', 8, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1634, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_containerNumbers', 'Номера контейнеров', 'insuredObjects[0].cargo.containerNumbers', 9, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1635, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_containerAmount', 'Количество контейнеров', 'insuredObjects[0].cargo.containerAmount', 10, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1636, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_containerType', 'Тип контейнера', 'insuredObjects[0].cargo.containerType', 11, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1637, 1625, 1, 'INSURANCE_CONTRACT', 'io_cargo_containerTypeEn', 'Тип контейнера (EN)', 'insuredObjects[0].cargo.containerTypeEn', 12, 'IN', 'STRING', NULL, NULL, false);
    INSERT INTO mt_attribute_def VALUES (1638, 1218, 1, 'INSURANCE_CONTRACT', 'io_shipment', 'Перевозка', 'insuredObjects[0].shipment', 132, 'OBJECT', 'OBJECT', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1610, 1638, 1, 'INSURANCE_CONTRACT', 'io_cd_transport', 'Транспорт', 'insuredObjects[0].cargoDelivery.transports[*]', 141, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1611, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_transport_nameRu', 'Наименование транспорта (RU)', 'insuredObjects[0].cargoDelivery.transports[*].nameRu', 2, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1612, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_transport_nameEn', 'Наименование транспорта (EN)', 'insuredObjects[0].cargoDelivery.transports[*].nameEn', 3, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1613, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_transport_registrationNumber', 'Регистрационный номер', 'insuredObjects[0].cargoDelivery.transports[*].registrationNumber', 4, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1614, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_transport_organization', 'Организация перевозчика', 'insuredObjects[0].cargoDelivery.transports[*].organization', 5, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1604, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_conditionCarriage', 'Условия перевозки', 'insuredObjects[0].cargoDelivery.transports[*].conditionCarriage', 4, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1605, 1604, 1, 'INSURANCE_CONTRACT', 'io_cd_requirementTransport', 'Доп. требование к ТС', 'insuredObjects[0].cargoDelivery.transports[*].requirements.requirementTransport', 5, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1606, 1604, 1, 'INSURANCE_CONTRACT', 'io_cd_temperatureControlled', 'Контролируемая температура', 'insuredObjects[0].cargoDelivery.transports[*].requirements.temperatureControlled', 6, 'IN', 'BOOLEAN', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1607, 1604, 1, 'INSURANCE_CONTRACT', 'io_cd_fragile', 'Хрупкий', 'insuredObjects[0].cargoDelivery.transports[*].requirements.fragile', 10, 'IN', 'BOOLEAN', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1615, 1610, 1, 'INSURANCE_CONTRACT', 'io_cd_transport_ship', 'Судно', 'insuredObjects[0].cargoDelivery.transports[*].ship', 6, 'OBJECT', 'OBJECT', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1616, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_nameRu', 'Наименование судна (RU)', 'insuredObjects[0].cargoDelivery.transports[*].ship.nameRu', 1, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1617, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_nameEn', 'Наименование судна (EN)', 'insuredObjects[0].cargoDelivery.transports[*].ship.nameEn', 2, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1618, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_class', 'Класс судна', 'insuredObjects[0].cargoDelivery.transports[*].ship.class', 3, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1619, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_imo', 'Номер IMO', 'insuredObjects[0].cargoDelivery.transports[*].ship.imo', 4, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1620, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_flag', 'Флаг судна', 'insuredObjects[0].cargoDelivery.transports[*].ship.flag', 5, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1621, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_constructionDate', 'Дата постройки', 'insuredObjects[0].cargoDelivery.transports[*].ship.constructionDate', 6, 'IN', 'STRING', NULL, NULL, false);
                INSERT INTO mt_attribute_def VALUES (1622, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_ownerCountryCode', 'Страна судовладельца', 'insuredObjects[0].cargoDelivery.transports[*].ship.ownerCountryCode', 7, 'IN', 'STRING', NULL, 'country2', false);
                INSERT INTO mt_attribute_def VALUES (1623, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_managerCountryCode', 'Страна менеджера', 'insuredObjects[0].cargoDelivery.transports[*].ship.managerCountryCode', 8, 'IN', 'STRING', NULL, 'country2', false);
                INSERT INTO mt_attribute_def VALUES (1624, 1615, 1, 'INSURANCE_CONTRACT', 'io_cd_ship_operatorCountryCode', 'Страна оператора', 'insuredObjects[0].cargoDelivery.transports[*].ship.operatorCountryCode', 9, 'IN', 'STRING', NULL, 'country2', false);
        INSERT INTO mt_attribute_def VALUES (1640, 1638, 1, 'INSURANCE_CONTRACT', 'io_address_departure', 'Адрес отправления', 'insuredObjects[0].addresses[?(@.typeCode=''DEPARTURE'')]', 142, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1641, 1640, 1, 'INSURANCE_CONTRACT', 'io_address_departure_countryCode', 'Страна', 'insuredObjects[0].addresses[?(@.typeCode=''DEPARTURE'')].countryCode', 1, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1642, 1640, 1, 'INSURANCE_CONTRACT', 'io_address_departure_addressStr', 'Адрес', 'insuredObjects[0].addresses[?(@.typeCode=''DEPARTURE'')].addressStr', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1643, 1638, 1, 'INSURANCE_CONTRACT', 'io_address_transit', 'Адрес транзита', 'insuredObjects[0].addresses[?(@.typeCode=''TRANSIT'')]', 143, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1644, 1643, 1, 'INSURANCE_CONTRACT', 'io_address_transit_countryCode', 'Страна', 'insuredObjects[0].addresses[?(@.typeCode=''TRANSIT'')].countryCode', 1, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1645, 1643, 1, 'INSURANCE_CONTRACT', 'io_address_transit_addressStr', 'Адрес', 'insuredObjects[0].addresses[?(@.typeCode=''TRANSIT'')].addressStr', 2, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1646, 1638, 1, 'INSURANCE_CONTRACT', 'io_address_arrival', 'Адрес прибытия', 'insuredObjects[0].addresses[?(@.typeCode=''ARRIVAL'')]', 144, 'OBJECT', 'OBJECT', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1647, 1646, 1, 'INSURANCE_CONTRACT', 'io_address_arrival_countryCode', 'Страна', 'insuredObjects[0].addresses[?(@.typeCode=''ARRIVAL'')].countryCode', 1, 'IN', 'STRING', NULL, NULL, false);
            INSERT INTO mt_attribute_def VALUES (1648, 1646, 1, 'INSURANCE_CONTRACT', 'io_address_arrival_addressStr', 'Адрес', 'insuredObjects[0].addresses[?(@.typeCode=''ARRIVAL'')].addressStr', 2, 'IN', 'STRING', NULL, NULL, false);



INSERT INTO mt_attribute_def VALUES (1490, NULL, 1, 'INSURANCE_CONTRACT', 'txt_insurer', 'Страховщик', '', 1116, 'TEXT', 'STRING', 'САО ВСК', NULL, false);
INSERT INTO mt_attribute_def VALUES (1491, NULL, 1, 'INSURANCE_CONTRACT', 'txt_header', 'Шапка номер от дата', '', 1119, 'TEXT', 'STRING', 'Договор страхования № {{pl_policyNumber}} от {{pl_issueDate|dd MMMM yyyy}}г.', NULL, false);
INSERT INTO mt_attribute_def VALUES (1492, NULL, 1, 'INSURANCE_CONTRACT', 'txt_policy_number', 'Номер договора', '', 1101, 'TEXT', 'STRING', 'Договор страхования № {{pl_policyNumber}} от {{pl_issueDate|dd.MM.yyyy}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1493, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_citizenship', 'Страхователь гражданство', '', 1122, 'TEXT', 'STRING', '{{ph_citizenship|country2}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1494, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_dob', 'Страхователь дата рождения', '', 1104, 'TEXT', 'STRING', '{{ph_birthDate|dd.MM.yyyy}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1495, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_address', 'Страхователь адрес регистрации', '', 1105, 'TEXT', 'STRING', 'Адрес регистрации: {{ph_addr_addressStr}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1496, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_phone', 'Страхователь телефон', '', 1106, 'TEXT', 'STRING', 'Телефон: {{ph_phone}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1497, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_email', 'Страхователь адрес электронной почты', '', 1107, 'TEXT', 'STRING', '{{ph_email}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1498, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_id', 'Страхователь документ, удостоверяющий личность наименование', '', 1108, 'TEXT', 'STRING', '{{#if ph_doc_serial}}серия: {{ph_doc_serial}}{{/if}}{{#if ph_doc_number}}  номер: {{ph_doc_number}}{{/if}}{{#if ph_doc_whom}}  кем выдан: {{ph_doc_whom}}{{/if}}{{#if ph_doc_dateIssue}}  дата выдачи:{{ph_doc_dateIssue|dd.MM.yyyy}}{{/if}}\n', NULL, false);
INSERT INTO mt_attribute_def VALUES (1499, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_id_serial', 'Страхователь документ серия', '', 1109, 'TEXT', 'STRING', 'Серия: {{ph_doc_serial}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1500, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_id_number', 'Страхователь документ номер', '', 1110, 'TEXT', 'STRING', 'Номер: {{ph_doc_number}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1501, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_id_date', 'Страхователь документ дата выдачи', '', 1111, 'TEXT', 'STRING', 'Дата выдачи: {{ph_doc_dateIssue|dd.MM.yyyy}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1502, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph_id_whom', 'Страхователь документ кем выдан', '', 1112, 'TEXT', 'STRING', '{{ph_doc_whom}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1503, NULL, 1, 'INSURANCE_CONTRACT', 'txt_sumInsured', 'Страховая сумма', '', 1121, 'TEXT', 'STRING', '{{io_sumInsured|money}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1504, NULL, 1, 'INSURANCE_CONTRACT', 'txt_premium', 'Страховая премия', '', 1123, 'TEXT', 'STRING', '{{pl_premium|money}} рублей.', NULL, false);
INSERT INTO mt_attribute_def VALUES (1505, NULL, 1, 'INSURANCE_CONTRACT', 'txt_paymentDate', 'Страховая премия уплачена', '', 1124, 'TEXT', 'STRING', '{{pl_paymentDate|dd MMMM yyyy}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1506, NULL, 1, 'INSURANCE_CONTRACT', 'txt_period_text', 'Период ответственности Страховщика', '', 1125, 'TEXT', 'STRING', 'с {{pl_startDate|date}} по {{pl_endDate|date}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1507, NULL, 1, 'INSURANCE_CONTRACT', 'txt_issueDate', 'Дата заключения договора', '', 1128, 'TEXT', 'STRING', '{{pl_issueDate|dd.MM.yyyy}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1508, NULL, 1, 'INSURANCE_CONTRACT', 'txt_start_period', 'Срок действия договора с', '', 1145, 'TEXT', 'STRING', 'с 00 часов {{pl_startDate|dd MMMM yyyy}}г. но не ранее времени фактической оплаты страховой премии в полном объеме.', NULL, false);
INSERT INTO mt_attribute_def VALUES (1509, NULL, 1, 'INSURANCE_CONTRACT', 'txt_end_period', 'Срок действия договора по', '', 1146, 'TEXT', 'STRING', 'до 24 часов {{pl_endDate|dd MMMM yyyy}}г.', NULL, false);
INSERT INTO mt_attribute_def VALUES (1510, NULL, 1, 'INSURANCE_CONTRACT', 'txt_sports', 'Все виды спорта', '', 1148, 'TEXT', 'STRING', '{{#if rf_sport1}}{{rf_sport1}}{{/if}}{{#if rf_sport2}},{{rf_sport2}}{{/if}}{{#if rf_sport3}},{{rf_sport3}}{{/if}}{{#if rf_sport4}},{{rf_sport4}}{{/if}}{{#if rf_sport5}},{{rf_sport5}}{{/if}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1511, NULL, 1, 'INSURANCE_CONTRACT', 'io_digest', 'Объект страхования', '', 1147, 'TEXT', 'STRING', '{{io_device_model}} {{io_device_name}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1512, NULL, 1, 'INSURANCE_CONTRACT', 'ph_digest', 'Страхователь ( для ЛК)', '', 1148, 'TEXT', 'STRING', '{{ph_lastName}} {{ph_firstName}} {{ph_middleName}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1513, NULL, 1, 'INSURANCE_CONTRACT', 'txt_pl_territory', 'Территория страхования', '', 1240, 'TEXT', 'STRING', 'Весь мир', NULL, false);
INSERT INTO mt_attribute_def VALUES (1514, NULL, 1, 'INSURANCE_CONTRACT', 'txt_pl_payment_frequency', 'Порядок уплаты премии', '', 1241, 'TEXT', 'STRING', 'единовременно', NULL, false);
INSERT INTO mt_attribute_def VALUES (1515, NULL, 1, 'INSURANCE_CONTRACT', 'txt_ph', 'Страхователь', '', 1243, 'TEXT', 'STRING', '{{ph_lastName}} {{ph_firstName}} {{ph_middleName}}', NULL, false);
INSERT INTO mt_attribute_def VALUES (1516, NULL, 1, 'INSURANCE_CONTRACT', 'txt', 'txt', '', 1243, 'TEXT', 'STRING', '', NULL, false);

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
        INSERT INTO mt_attribute_def VALUES (1966, 1960, 1, 'PARTY', 'org_legalForm', 'Организационно-правовая форма', 'organization.legalForm', 6, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1967, 1960, 1, 'PARTY', 'org_kpp', 'КПП', 'organization.kpp', 7, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1968, 1960, 1, 'PARTY', 'org_ogrn', 'ОГРН', 'organization.ogrn', 8, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1969, 1960, 1, 'PARTY', 'org_okpo', 'ОКПО', 'organization.okpo', 9, 'IN', 'STRING', NULL, NULL, false);
        INSERT INTO mt_attribute_def VALUES (1970, 1960, 1, 'PARTY', 'org_bic', 'БИК', 'organization.bic', 10, 'IN', 'STRING', NULL, NULL, false);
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

-- master_document_id только для OBJECT; остальным NULL (default колонки)
UPDATE mt_attribute_def SET master_document_id = 'PARTY'
WHERE id IN (1219, 1229, 1235, 1237, 1249, 1250, 1614);

UPDATE mt_attribute_def SET master_document_id = 'ADDRESS'
WHERE id IN (1231, 1246, 1640, 1643, 1646, 1983);

UPDATE mt_attribute_def SET master_document_id = 'DOCUMENT'
WHERE id IN (1234, 1248, 1820, 1984);

INSERT INTO pt_insurance_company VALUES (112, 1, 'sk', 'SK', 'active', '{}', 'ACTIVE', '2026-04-06 14:59:36.107812', '2026-04-06 14:59:36.107812');

