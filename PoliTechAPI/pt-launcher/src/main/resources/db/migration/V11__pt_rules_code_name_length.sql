-- Option rule code is "{addonCode}-{productCode}" (up to 50+1+30).
-- Rule name is "Option:" plus the addon name.

ALTER TABLE pt_rules ALTER COLUMN code TYPE varchar(128);
ALTER TABLE pt_rules ALTER COLUMN name TYPE varchar(320);
