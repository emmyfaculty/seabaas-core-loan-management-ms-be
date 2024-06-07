ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "account_name" varchar(255);

