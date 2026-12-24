ALTER TABLE mt_contract_model
    ADD COLUMN IF NOT EXISTS schema_json jsonb;

UPDATE mt_contract_model m
SET schema_json = COALESCE((
    SELECT jsonb_agg(item ORDER BY item_ord)
    FROM (
        SELECT
            jsonb_build_object(
                'varCode', a.var_code,
                'parentCode', p.var_code,
                'varName', a.var_name,
                'varPath', a.var_path,
                'varType', a.var_type,
                'varDataType', a.var_data_type,
                'varValue', COALESCE(a.var_value, ''),
                'varNr', a.var_ord::text,
                'varList', a.var_list,
                'format', a.var_format,
                'example', a.var_example,
                'isSystem', a.is_system,
                'defaultState', a.default_state,
                'masterDocumentId', a.master_document_id
            ) AS item,
            row_number() OVER (
                ORDER BY (a.parent_id IS NOT NULL), a.parent_id NULLS FIRST, a.var_ord, a.id
            ) AS item_ord
        FROM mt_attribute_def a
        LEFT JOIN mt_attribute_def p ON p.id = a.parent_id
        WHERE a.tenant_id = m.tid
          AND a.document_id = m.code
    ) s
), '[]'::jsonb)
WHERE m.schema_json IS NULL;
