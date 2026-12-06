-- Optimistic lock for concurrent LOB / product-version edits
ALTER TABLE pt_lobs
    ADD COLUMN IF NOT EXISTS lock_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE pt_product_versions
    ADD COLUMN IF NOT EXISTS lock_version BIGINT NOT NULL DEFAULT 0;
