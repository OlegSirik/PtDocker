-- Тенант demo (tid=10): учётные записи и копия справочников из tid=1.

-- Создает DEMO tenant, client, account и привязывает к нему пользователя tnt_admin

-- 1. Создать ROOT tenant, если его еще нет
INSERT INTO acc_tenants (id, name, code, auth_type, storage_type, auth_config, record_status, created_at, updated_at)
SELECT 10, 'demo', 'demo', 'LOCAL_JWT', 'DB', '{}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_tenants WHERE id = 10);

-- 2. Создать ROOT client, если его еще нет
INSERT INTO acc_clients (tid, id, auth_client_id, name, auth_level, record_status, created_at, updated_at)
SELECT 10, 12, 'sys', 'ROOT Client', 'USER', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_clients WHERE id = 12);

-- 3. Создать ROOT account с типом ROOT, если его еще нет
INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 10, 10, NULL, NULL, 'TENANT', 'DEMO', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '10');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 12, 10, 12, 10, 'CLIENT', 'Default Admin App Client', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'10.12');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 14, 10, 12, 12, 'TNT_ADMIN', 'TNT_ADMIN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'10');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 16, 10, 12, 12, 'PRODUCT_ADMIN', 'PRODUCT_ADMIN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'10');

INSERT INTO acc_accounts (id, tid, client_id, parent_id, node_type, name, created_at, updated_at, id_path)
values( 18, 10, 12, 12, 'ACCOUNT', 'Default account for client', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,'10.12.18');

UPDATE acc_clients SET default_account_id = 18 where id = 12;

-- 4. Создать логин sys_admin, если его еще нет
INSERT INTO acc_logins (tid, user_login, full_name, created_at, updated_at)
SELECT 10, 'demo', 'demo', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_logins WHERE tid = 10 AND user_login = 'demo');

INSERT INTO acc_logins (tid, user_login, full_name, created_at, updated_at)
SELECT 10, 'demo1', 'demo1', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM acc_logins WHERE tid = 10 AND user_login = 'demo1');

update acc_logins
    set "password" = ('$2a$10$atj8WRXny4D2eLFjTv5eR.PI4tfo6DGM1yWyC8DpBgu2pmUw3XXMm')
where user_login = 'demo' and tid = 10;

update acc_logins
    set "password" = ('$2a$10$hqKz4zb0sh73dG.jerXlK.hRxmemyVlTZ5o62qTb3j6sql8QFfUZq')
where user_login = 'demo1' and tid = 10;


-- 5. Привязать sys_admin к ROOT account с ролью SYS_ADMIN
INSERT INTO acc_account_logins (tid, client_id, account_id, user_login, is_default, created_at, updated_at)
SELECT 10, 12, 14, 'demo', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM acc_account_logins
    WHERE tid = 10 AND user_login = 'demo' AND account_id = 14
);

INSERT INTO acc_account_logins (tid, client_id, account_id, user_login, is_default, created_at, updated_at)
SELECT 10, 12, 16, 'demo', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM acc_account_logins
    WHERE tid = 10 AND user_login = 'demo' AND account_id = 16
);

INSERT INTO acc_account_logins (tid, client_id, account_id, user_login, is_default, created_at, updated_at)
SELECT 10, 12, 16, 'demo1', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM acc_account_logins
    WHERE tid = 10 AND user_login = 'demo1' AND account_id = 16
);

INSERT INTO pt_insurance_company VALUES (110, 10, 'sk', 'SK', 'active', 
'{
  "contractText": "Страховая компания, адрес ул. Строителей д.3., лицензия №234324234234234324",
  "contractRepresentative": "Директор по продажам Сидоров В.В."
}', 
'ACTIVE', '2026-04-06 14:59:36.107812', '2026-04-06 14:59:36.107812');

-- === former V4__demo_tenant_catalog_copy.sql ===
-- Copy ref catalogs sys (tid=1) → DEMO (tid=10).
-- Contract schema attrs are loaded from bootstrap JSON (not copied here).

INSERT INTO mt_contract_model (tid, code, name)
SELECT 10, s.code, s.name
FROM mt_contract_model s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM mt_contract_model x
      WHERE x.tid = 10
        AND x.code = s.code
  );

INSERT INTO pt_refdicts (tid, code, name)
SELECT 10, s.code, s.name
FROM pt_refdicts s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM pt_refdicts x
      WHERE x.tid = 10
        AND x.code = s.code
  );

INSERT INTO pt_refdata (tid, ref_code, md_code, md_name)
SELECT 10, s.ref_code, s.md_code, s.md_name
FROM pt_refdata s
WHERE s.tid = 1
  AND NOT EXISTS (
      SELECT 1
      FROM pt_refdata x
      WHERE x.tid = 10
        AND x.ref_code = s.ref_code
        AND x.md_code = s.md_code
  );
