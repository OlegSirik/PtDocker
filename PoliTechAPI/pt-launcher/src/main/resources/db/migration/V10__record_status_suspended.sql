-- Align product soft-delete and rule disable with ref_record_statuses.SUSPENDED.
-- Safe on a fresh V1 (constraint already allows SUSPENDED; updates match zero rows).

UPDATE pt_products
SET record_status = 'SUSPENDED'
WHERE record_status = 'DELETED';

UPDATE pt_rules
SET record_status = 'SUSPENDED'
WHERE record_status = 'INACTIVE';

ALTER TABLE pt_rules DROP CONSTRAINT IF EXISTS chk_pt_rules_status;

ALTER TABLE pt_rules
    ADD CONSTRAINT chk_pt_rules_status
        CHECK (record_status IN ('ACTIVE', 'SUSPENDED', 'DELETED'));
