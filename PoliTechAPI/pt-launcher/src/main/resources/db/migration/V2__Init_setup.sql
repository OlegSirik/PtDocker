-- Общие справочники и данные системного тенанта (tid=1).
-- Копирование в demo (tid=10) — V3__demo_tenant.sql.

-- Миграция для создания системного администратора (SYS_ADMIN)
-- Создает ROOT tenant, client, account и привязывает к нему пользователя sys_admin

-- 1. Создать ROOT tenant, если его еще нет
INSERT INTO acc_tenants (id, name, code, auth_type, storage_type, auth_config, record_status, created_at, updated_at)
SELECT 1, 'sys', 'sys', 'LOCAL_JWT', 'DB', '{}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_tenants WHERE id = 1);

-- 2. Создать ROOT client, если его еще нет
INSERT INTO acc_clients (tid, id, auth_client_id, name, auth_level, record_status, created_at, updated_at)
SELECT 1, 2, 'sys', 'ROOT Client', 'USER', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_clients WHERE id = 1);

-- 3. Создать ROOT account с типом ROOT, если его еще нет
INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 1, 1, NULL, NULL, 'TENANT', 'SYS', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '1');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 2, 1, 2, 1, 'CLIENT', 'Admin Client', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'1.2');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 3, 1, 2, 2, 'SYS_ADMIN', 'Sys Admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'1');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 4, 1, 2, 2, 'ACCOUNT', 'Default account', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'1.2.4');

UPDATE acc_clients SET default_account_id = 4 where id = 2;

-- 4. Создать логин sys_admin, если его еще нет
INSERT INTO acc_logins (tid, user_login, full_name, created_at, updated_at)
SELECT 1, 'sys_admin', 'sys_admin', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_logins WHERE tid = 1 AND user_login = 'sys_admin');

update acc_logins
    set "password" = ('$2a$10$cT1hdYm9sAvP8oXcGwE/euBMoSmoJq7IlXQSfknwBTgDcH2OD/aI.')
where user_login = 'sys_admin';

-- 5. Привязать sys_admin к ROOT account с ролью SYS_ADMIN
INSERT INTO acc_account_logins (tid, client_id, account_id, user_login, is_default, created_at, updated_at)
SELECT 1, 2, 3, 'sys_admin', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM acc_account_logins
    WHERE tid = 1 AND user_login = 'sys_admin' AND account_id = 3
);


INSERT INTO pt_insurance_company VALUES (112, 1, 'sk', 'SK', 'active', 
'{
  "contractText": "Страховая компания, адрес ул. Строителей д.3., лицензия №234324234234234324",
  "contractRepresentative": "Директор по продажам Сидоров В.В."
}', 
'ACTIVE', '2026-04-06 14:59:36.107812', '2026-04-06 14:59:36.107812');

-- Глобальный каталог LK policy-entry pages (после создания sys tenant tid=1)
INSERT INTO pt_policy_forms (tid, page_id, title, io_type, record_status)
SELECT 1, v.page_id, v.title, v.io_type, 'ACTIVE'
FROM (VALUES
    ('ns-policy', 'Несчастный случай', 'PERSON'),
    ('policy_gad001', 'Страхование техники', 'DEVICE')
) AS v(page_id, title, io_type)
WHERE NOT EXISTS (
    SELECT 1 FROM pt_policy_forms x
    WHERE x.tid = 1 AND x.page_id = v.page_id AND x.record_status = 'ACTIVE'
);

-- === former V3__ref_data.sql ===
-- Справочники pt_refdicts / pt_refdata (seed tid=1).
-- Copy на DEMO (tid=10) — V3__demo_tenant.sql.

INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'fns-dul', 'fns-dul');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'country2', 'country2');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'deviceType', 'deviceType');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'familyState', 'familyState');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'gender', 'gender');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'identifierType', 'identifierType');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'installmentType', 'installmentType');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'yesNo', 'yesNo');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'cargoCategory', 'cargoCategory');
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'cargoCondition', 'cargoCondition');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '1', 'Паспорт гражданина СССР');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '2', 'Загранпаспорт гражданина СССР');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '3', 'Свидетельство о рождении');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '4', 'Удостоверение личности офицера');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '5', 'Справка об освобождении из места лишения свободы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '6', 'Паспорт Минморфлота');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '7', 'Военный билет');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '8', 'Временное удостоверение, выданное взамен военного билета');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '9', 'Дипломатический паспорт');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '10', 'Паспорт иностранного гражданина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '11', 'Свидетельство о рассмотрении ходатайства о признании лица беженцем на территории РФ по существу');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '12', 'Вид на жительство в Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '13', 'Удостоверение беженца');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '14', 'Временное удостоверение личности гражданина Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '15', 'Разрешение на временное проживание в Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '16', 'Временное удостоверение личности лица без гражданства в РФ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '18', 'Свидетельство о предоставлении временного убежища на территории Российской Федерации (до 01.01.2013)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '19', 'Свидетельство о предоставлении временного убежища на территории Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '21', 'Паспорт гражданина Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '22', 'Паспорт гражданина РФ, удостоверяющий личность гражданина РФ за пределами территории РФ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '23', 'Свидетельство о рождении, выданное уполномоченным органом иностранного государства');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '24', 'Удостоверение личности военнослужащего Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '26', 'Паспорт моряка');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '27', 'Военный билет офицера запаса');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '28', 'Служебный паспорт гражданина Российской Федерации');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '60', 'Документы, подтверждающие факт регистрации по месту жительства (пребывания)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '61', 'Свидетельство о регистрации по месту жительства');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '62', 'Вид на жительство иностранного гражданина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '63', 'Свидетельство о регистрации по месту пребывания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '81', 'Свидетельство о смерти');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'fns-dul', '91', 'Иные документы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AF', 'Афганистан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AX', 'Аландские острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AL', 'Албания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DZ', 'Алжир');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AS', 'Американское Самоа');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AD', 'Андорра');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AO', 'Ангола');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AI', 'Ангилья');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AQ', 'Антарктида');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AG', 'Антигуа и Барбуда');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AR', 'Аргентина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AM', 'Армения');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AW', 'Аруба');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AU', 'Австралия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AT', 'Австрия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AZ', 'Азербайджан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BS', 'Багамы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BH', 'Бахрейн');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BD', 'Бангладеш');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BB', 'Барбадос');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BY', 'Беларусь');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BE', 'Бельгия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BZ', 'Белиз');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BJ', 'Бенин');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BM', 'Бермуды');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BT', 'Бутан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BO', 'Боливия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BQ', 'Бонайре, Синт-Эстатиус и Саба');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BA', 'Босния и Герцеговина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BW', 'Ботсвана');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BV', 'Остров Буве');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BR', 'Бразилия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IO', 'Британская территория в Индийском океане');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BN', 'Бруней');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BG', 'Болгария');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BF', 'Буркина-Фасо');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BI', 'Бурунди');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CV', 'Кабо-Верде');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KH', 'Камбоджа');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CM', 'Камерун');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CA', 'Канада');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KY', 'Каймановы острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CF', 'Центральноафриканская Республика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TD', 'Чад');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CL', 'Чили');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CN', 'Китай');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CX', 'Остров Рождества');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CC', 'Кокосовые острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CO', 'Колумбия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KM', 'Коморы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CG', 'Конго');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CD', 'Конго, Демократическая Республика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CK', 'Острова Кука');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CR', 'Коста-Рика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CI', 'Кот-д''Ивуар');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HR', 'Хорватия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CU', 'Куба');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CW', 'Кюрасао');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CY', 'Кипр');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CZ', 'Чехия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DK', 'Дания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DJ', 'Джибути');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DM', 'Доминика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DO', 'Доминиканская Республика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'EC', 'Эквадор');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'EG', 'Египет');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SV', 'Сальвадор');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GQ', 'Экваториальная Гвинея');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ER', 'Эритрея');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'EE', 'Эстония');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SZ', 'Эсватини');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ET', 'Эфиопия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FK', 'Фолклендские острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FO', 'Фарерские острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FJ', 'Фиджи');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FI', 'Финляндия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FR', 'Франция');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GF', 'Французская Гвиана');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PF', 'Французская Полинезия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TF', 'Французские Южные территории');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GA', 'Габон');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GM', 'Гамбия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GE', 'Грузия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'DE', 'Германия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GH', 'Гана');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GI', 'Гибралтар');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GR', 'Греция');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GL', 'Гренландия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GD', 'Гренада');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GP', 'Гваделупа');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GU', 'Гуам');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GT', 'Гватемала');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GG', 'Гернси');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GN', 'Гвинея');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GW', 'Гвинея-Бисау');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GY', 'Гайана');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HT', 'Гаити');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HM', 'Остров Херд и острова Макдональд');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VA', 'Ватикан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HN', 'Гондурас');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HK', 'Гонконг');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'HU', 'Венгрия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IS', 'Исландия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IN', 'Индия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ID', 'Индонезия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IR', 'Иран');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IQ', 'Ирак');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IE', 'Ирландия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IM', 'Остров Мэн');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IL', 'Израиль');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'IT', 'Италия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'JM', 'Ямайка');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'JP', 'Япония');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'JE', 'Джерси');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'JO', 'Иордания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KZ', 'Казахстан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KE', 'Кения');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KI', 'Кирибати');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KP', 'Корейская Народно-Демократическая Республика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KR', 'Корея, Республика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KW', 'Кувейт');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KG', 'Кыргызстан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LA', 'Лаос');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LV', 'Латвия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LB', 'Ливан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LS', 'Лесото');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LR', 'Либерия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LY', 'Ливия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LI', 'Лихтенштейн');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LT', 'Литва');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LU', 'Люксембург');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MO', 'Макао');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MG', 'Мадагаскар');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MW', 'Малави');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MY', 'Малайзия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MV', 'Мальдивы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ML', 'Мали');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MT', 'Мальта');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MH', 'Маршалловы острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MQ', 'Мартиника');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MR', 'Мавритания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MU', 'Маврикий');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'YT', 'Майотта');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MX', 'Мексика');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'FM', 'Микронезия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MD', 'Молдова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MC', 'Монако');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MN', 'Монголия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ME', 'Черногория');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MS', 'Монтсеррат');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MA', 'Марокко');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MZ', 'Мозамбик');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MM', 'Мьянма');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NA', 'Намибия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NR', 'Науру');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NP', 'Непал');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NL', 'Нидерланды');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NC', 'Новая Каледония');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NZ', 'Новая Зеландия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NI', 'Никарагуа');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NE', 'Нигер');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NG', 'Нигерия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NU', 'Ниуэ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NF', 'Остров Норфолк');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MK', 'Северная Македония');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MP', 'Северные Марианские острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'NO', 'Норвегия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'OM', 'Оман');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PK', 'Пакистан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PW', 'Палау');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PS', 'Палестина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PA', 'Панама');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PG', 'Папуа — Новая Гвинея');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PY', 'Парагвай');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PE', 'Перу');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PH', 'Филиппины');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PN', 'Питкэрн');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PL', 'Польша');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PT', 'Португалия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PR', 'Пуэрто-Рико');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'QA', 'Катар');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'RE', 'Реюньон');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'RO', 'Румыния');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'RU', 'Россия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'RW', 'Руанда');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'BL', 'Сен-Бартелеми');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SH', 'Святая Елена, Вознесения и Тристан-да-Кунья');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'KN', 'Сент-Китс и Невис');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LC', 'Сент-Люсия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'MF', 'Сен-Мартен');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'PM', 'Сен-Пьер и Микелон');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VC', 'Сент-Винсент и Гренадины');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'WS', 'Самоа');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SM', 'Сан-Марино');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ST', 'Сан-Томе и Принсипи');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SA', 'Саудовская Аравия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SN', 'Сенегал');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'RS', 'Сербия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SC', 'Сейшелы');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SL', 'Сьерра-Леоне');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SG', 'Сингапур');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SX', 'Синт-Мартен');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SK', 'Словакия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SI', 'Словения');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SB', 'Соломоновы острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SO', 'Сомали');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ZA', 'Южная Африка');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GS', 'Южная Георгия и Южные Сандвичевы острова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SS', 'Южный Судан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ES', 'Испания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'LK', 'Шри-Ланка');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SD', 'Судан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SR', 'Суринам');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SJ', 'Шпицберген и Ян-Майен');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SE', 'Швеция');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'CH', 'Швейцария');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'SY', 'Сирия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TW', 'Тайвань');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TJ', 'Таджикистан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TZ', 'Танзания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TH', 'Таиланд');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TL', 'Тимор-Лесте');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TG', 'Того');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TK', 'Токелау');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TO', 'Тонга');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TT', 'Тринидад и Тобаго');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TN', 'Тунис');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TR', 'Турция');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TM', 'Туркменистан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TC', 'Теркс и Кайкос');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'TV', 'Тувалу');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'UG', 'Уганда');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'UA', 'Украина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'AE', 'Объединенные Арабские Эмираты');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'GB', 'Великобритания');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'US', 'Соединенные Штаты');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'UM', 'Внешние малые острова США');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'UY', 'Уругвай');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'UZ', 'Узбекистан');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VU', 'Вануату');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VE', 'Венесуэла');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VN', 'Вьетнам');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VG', 'Виргинские острова, Британские');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'VI', 'Виргинские острова, США');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'WF', 'Уоллис и Футуна');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'EH', 'Западная Сахара');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'YE', 'Йемен');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ZM', 'Замбия');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'country2', 'ZW', 'Зимбабве');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'gender', 'F', 'Женский');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'gender', 'M', 'Мужской');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'yesNo', 'N', 'Нет');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'yesNo', 'Y', 'Да');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'HOME-DEVICE', 'крупная и мелкая бытовая техника');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'DIGITAL-DEVICE', 'цифровая техника');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'TABLET', 'TABLET');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'NETBOOK', 'NETBOOK');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'LAPTOP', 'LAPTOP');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'MOBILE-PHONE', 'MOBILE-PHONE');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'SMARTPHONE', 'SMARTPHONE');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'PORT-AUDIO-VIDEO', 'PORT-AUDIO-VIDEO');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'E-BOOK', 'E-BOOK');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'CAR-NAVIGATOR', 'CAR-NAVIGATOR');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'CAR-DVR', 'CAR-DVR');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'GAME-CONSOLE', 'GAME-CONSOLE');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'deviceType', 'SMART-WATCH', 'SMART-WATCH');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'SINGLE', 'Холост / Не замужем');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'MARRIED', 'Состоит в браке');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'DIVORCED', 'Разведен(а)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'WIDOWED', 'Вдовец / Вдова');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'CIVIL_MARRIAGE', 'Гражданский брак');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'familyState', 'SEPARATED', 'Раздельное проживание');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'PASSPORT', 'Паспорт гражданина РФ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'BIRTH_CERTIFICATE', 'Свидетельство о рождении');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'FOREIGN_PASSPORT', 'Загранпаспорт гражданина РФ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'DRIVER_LICENSE', 'Водительское удостоверение');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'MILITARY_ID', 'Военный билет');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'SERVICE_PASSPORT', 'Служебный паспорт');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'DIPLOMATIC_PASSPORT', 'Дипломатический паспорт');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'SEAMAN_PASSPORT', 'Паспорт моряка');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'FOREIGN_PASSPORT_FOREIGN', 'Паспорт иностранного гражданина');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'RESIDENCE_PERMIT', 'Вид на жительство');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'TEMPORARY_RESIDENCE', 'Разрешение на временное проживание');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'REFUGEE_CERTIFICATE', 'Удостоверение беженца');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'STATELESS_PASSPORT', 'Паспорт лица без гражданства');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'BIRTH_CERTIFICATE_FOREIGN', 'Свидетельство о рождении (иностранное)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'identifierType', 'OTHER', 'Иной документ');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'SINGLE', 'Полная оплата премии одним платежом');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'SEMI_ANNUAL', '2 платежа в год (раз в 6 месяцев)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'QUARTERLY', '4 платежа в год (раз в 3 месяца)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'MONTHLY', '12 платежей в год');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'BI_MONTHLY', '6 платежей в год (раз в 2 месяца)');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'installmentType', 'ANNUAL', '1 платеж в год');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'cargoCategory', 'ОЦГ', 'особо ценный груз');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'cargoCategory', 'ПГ', 'прочий груз');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'cargoCondition', 'NEW', 'новый');
INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES (1, 'cargoCondition', 'USED', 'б/у');

-- =============================================================================
-- currencyCode (из бывшего V19)
-- =============================================================================
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'currencyCode', 'Валюты');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES
    (1, 'currencyCode', 'RUB', 'Российский рубль'),
    (1, 'currencyCode', 'USD', 'Доллар США'),
    (1, 'currencyCode', 'EUR', 'Евро'),
    (1, 'currencyCode', 'CNY', 'Китайский юань'),
    (1, 'currencyCode', 'GBP', 'Фунт стерлингов'),
    (1, 'currencyCode', 'CHF', 'Швейцарский франк'),
    (1, 'currencyCode', 'JPY', 'Японская иена'),
    (1, 'currencyCode', 'KZT', 'Казахстанский тенге'),
    (1, 'currencyCode', 'BYN', 'Белорусский рубль'),
    (1, 'currencyCode', 'AMD', 'Армянский драм'),
    (1, 'currencyCode', 'AZN', 'Азербайджанский манат'),
    (1, 'currencyCode', 'KGS', 'Киргизский сом'),
    (1, 'currencyCode', 'TJS', 'Таджикский сомони'),
    (1, 'currencyCode', 'UZS', 'Узбекский сум'),
    (1, 'currencyCode', 'TRY', 'Турецкая лира'),
    (1, 'currencyCode', 'AED', 'Дирхам ОАЭ'),
    (1, 'currencyCode', 'INR', 'Индийская рупия'),
    (1, 'currencyCode', 'KRW', 'Южнокорейская вона'),
    (1, 'currencyCode', 'HKD', 'Гонконгский доллар'),
    (1, 'currencyCode', 'SGD', 'Сингапурский доллар'),
    (1, 'currencyCode', 'CAD', 'Канадский доллар'),
    (1, 'currencyCode', 'AUD', 'Австралийский доллар'),
    (1, 'currencyCode', 'NZD', 'Новозеландский доллар'),
    (1, 'currencyCode', 'SEK', 'Шведская крона'),
    (1, 'currencyCode', 'NOK', 'Норвежская крона'),
    (1, 'currencyCode', 'DKK', 'Датская крона'),
    (1, 'currencyCode', 'PLN', 'Польский злотый'),
    (1, 'currencyCode', 'CZK', 'Чешская крона'),
    (1, 'currencyCode', 'HUF', 'Венгерский форинт'),
    (1, 'currencyCode', 'RON', 'Румынский лей'),
    (1, 'currencyCode', 'BGN', 'Болгарский лев'),
    (1, 'currencyCode', 'UAH', 'Украинская гривна'),
    (1, 'currencyCode', 'GEL', 'Грузинский лари'),
    (1, 'currencyCode', 'XDR', 'СДР (специальные права заимствования)');

-- =============================================================================
-- paymentType (из бывшего V20)
-- =============================================================================
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'paymentType', 'Способы оплаты');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES
    (1, 'paymentType', 'CASH', 'Наличные'),
    (1, 'paymentType', 'CARD', 'Банковская карта'),
    (1, 'paymentType', 'SBP', 'СБП'),
    (1, 'paymentType', 'BANK_TRANSFER', 'Банковский перевод');

-- =============================================================================
-- contractCurrencyCode (из бывшего V21)
-- =============================================================================
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'contractCurrencyCode', 'Валюта договора');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES
    (1, 'contractCurrencyCode', 'RUB', 'Российский рубль');

-- =============================================================================
-- addressType
-- =============================================================================
INSERT INTO pt_refdicts (tid, code, name) VALUES (1, 'addressType', 'Типы адресов');

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name) VALUES
    (1, 'addressType', 'REGISTRATION', 'Адрес регистрации'),
    (1, 'addressType', 'RESIDENTIAL', 'Адрес фактического проживания'),
    (1, 'addressType', 'POSTAL', 'Почтовый адрес'),
    (1, 'addressType', 'LEGAL', 'Юридический адрес'),
    (1, 'addressType', 'TEMPORARY_RESIDENCE', 'Адрес временного проживания'),
    (1, 'addressType', 'PROPERTY', 'Адрес застрахованного имущества'),
    (1, 'addressType', 'INSURED_OBJECT', 'Адрес нахождения застрахованного объекта');
