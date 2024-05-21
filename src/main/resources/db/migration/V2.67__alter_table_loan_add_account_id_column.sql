
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "account_id" varchar(100);
