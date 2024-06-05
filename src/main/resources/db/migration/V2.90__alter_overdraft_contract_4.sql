ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "product_name" varchar(255);

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "date_updated" timestamp;
