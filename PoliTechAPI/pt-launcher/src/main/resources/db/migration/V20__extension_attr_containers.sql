-- Контейнеры расширяемых атрибутов: policy.attributes (pl_attr) и insuredObjects[0].attributes (io_attr).
-- Greenfield: уже в V3. Эта миграция — для существующих БД + копирование во все tenant'ы с INSURANCE_CONTRACT.

-- =============================================================================
-- tid=1: pl_attr under policy
-- =============================================================================
INSERT INTO mt_attribute_def (
    id, parent_id, tenant_id, document_id, var_code, var_name, var_path,
    var_ord, var_type, var_data_type, var_value, var_list, is_system, default_state
)
SELECT
    nextval('mt_seq'),
    p.id,
    1,
    'INSURANCE_CONTRACT',
    'pl_attr',
    'Дополнительные параметры договора',
    'attributes',
    450,
    'OBJECT',
    'OBJECT',
    '',
    NULL,
    true,
    'ENABLED'
FROM mt_attribute_def p
WHERE p.tenant_id = 1
  AND p.document_id = 'INSURANCE_CONTRACT'
  AND p.var_code = 'policy'
  AND NOT EXISTS (
      SELECT 1
      FROM mt_attribute_def x
      WHERE x.tenant_id = 1
        AND x.document_id = 'INSURANCE_CONTRACT'
        AND x.var_code = 'pl_attr'
  );

-- =============================================================================
-- tid=1: io_attr under insuredObject
-- =============================================================================
INSERT INTO mt_attribute_def (
    id, parent_id, tenant_id, document_id, var_code, var_name, var_path,
    var_ord, var_type, var_data_type, var_value, var_list, is_system, default_state
)
SELECT
    nextval('mt_seq'),
    p.id,
    1,
    'INSURANCE_CONTRACT',
    'io_attr',
    'Дополнительные параметры объекта',
    'insuredObjects[0].attributes',
    20,
    'OBJECT',
    'OBJECT',
    '',
    NULL,
    false,
    'ENABLED'
FROM mt_attribute_def p
WHERE p.tenant_id = 1
  AND p.document_id = 'INSURANCE_CONTRACT'
  AND p.var_code = 'insuredObject'
  AND NOT EXISTS (
      SELECT 1
      FROM mt_attribute_def x
      WHERE x.tenant_id = 1
        AND x.document_id = 'INSURANCE_CONTRACT'
        AND x.var_code = 'io_attr'
  );

-- =============================================================================
-- Other tenants: copy pl_attr / io_attr from tid=1 if missing
-- =============================================================================
INSERT INTO mt_attribute_def (
    id, parent_id, tenant_id, document_id, var_code, var_name, var_path,
    var_ord, var_type, var_data_type, var_value, var_list, is_system,
    default_state, master_document_id
)
SELECT
    nextval('mt_seq'),
    parent_t.id,
    t.tenant_id,
    src.document_id,
    src.var_code,
    src.var_name,
    src.var_path,
    src.var_ord,
    src.var_type,
    src.var_data_type,
    src.var_value,
    src.var_list,
    src.is_system,
    COALESCE(src.default_state, 'ENABLED'),
    src.master_document_id
FROM mt_attribute_def src
JOIN (
    SELECT DISTINCT tenant_id
    FROM mt_attribute_def
    WHERE document_id = 'INSURANCE_CONTRACT'
      AND tenant_id <> 1
) t ON TRUE
JOIN mt_attribute_def parent_src
  ON parent_src.id = src.parent_id
JOIN mt_attribute_def parent_t
  ON parent_t.tenant_id = t.tenant_id
 AND parent_t.document_id = parent_src.document_id
 AND parent_t.var_code = parent_src.var_code
WHERE src.tenant_id = 1
  AND src.document_id = 'INSURANCE_CONTRACT'
  AND src.var_code IN ('pl_attr', 'io_attr')
  AND NOT EXISTS (
      SELECT 1
      FROM mt_attribute_def x
      WHERE x.tenant_id = t.tenant_id
        AND x.document_id = 'INSURANCE_CONTRACT'
        AND x.var_code = src.var_code
  );
