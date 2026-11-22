-- Копирование каталогов sys (tid=1) → DEMO (tid=10).
-- DEMO создаётся в V2__Init_setup.sql SQL-ом, без TenantService.newTenantCreated.
-- Аналог SchemaServiceImpl.newTenantCreated + RefDictAdminServiceImpl.newTenantCreated.

-- =============================================================================
-- mt_contract_model
-- =============================================================================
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

-- =============================================================================
-- mt_attribute_def (remap id / parent_id)
-- =============================================================================
CREATE TEMP TABLE mt_attr_demo_copy_map (
    old_id BIGINT PRIMARY KEY,
    new_id BIGINT NOT NULL
);

INSERT INTO mt_attr_demo_copy_map (old_id, new_id)
SELECT s.id, nextval('mt_seq')
FROM mt_attribute_def s
WHERE s.tenant_id = 1
  AND NOT EXISTS (
      SELECT 1
      FROM mt_attribute_def x
      WHERE x.tenant_id = 10
        AND x.document_id = s.document_id
        AND x.var_code = s.var_code
  );

INSERT INTO mt_attribute_def (
    id,
    parent_id,
    tenant_id,
    document_id,
    var_code,
    var_name,
    var_path,
    var_ord,
    var_type,
    var_data_type,
    var_value,
    var_list,
    is_system,
    default_state,
    master_document_id
)
SELECT
    m.new_id,
    NULL,
    10,
    s.document_id,
    s.var_code,
    s.var_name,
    s.var_path,
    s.var_ord,
    s.var_type,
    s.var_data_type,
    s.var_value,
    s.var_list,
    s.is_system,
    COALESCE(s.default_state, 'ENABLED'),
    s.master_document_id
FROM mt_attribute_def s
JOIN mt_attr_demo_copy_map m ON m.old_id = s.id;

UPDATE mt_attribute_def child
SET parent_id = COALESCE(pm.new_id, existing_parent.id)
FROM mt_attr_demo_copy_map m
JOIN mt_attribute_def s ON s.id = m.old_id
LEFT JOIN mt_attr_demo_copy_map pm ON pm.old_id = s.parent_id
LEFT JOIN mt_attribute_def src_parent ON src_parent.id = s.parent_id
LEFT JOIN mt_attribute_def existing_parent
    ON existing_parent.tenant_id = 10
   AND existing_parent.document_id = src_parent.document_id
   AND existing_parent.var_code = src_parent.var_code
WHERE child.id = m.new_id
  AND s.parent_id IS NOT NULL;

DROP TABLE IF EXISTS mt_attr_demo_copy_map;

-- =============================================================================
-- pt_refdicts / pt_refdata
-- =============================================================================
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
