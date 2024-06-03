ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "account_number" varchar(100),;

