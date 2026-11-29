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
