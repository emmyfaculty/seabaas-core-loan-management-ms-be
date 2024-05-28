
ALTER TABLE "loan_asset"
    ADD COLUMN IF NOT EXISTS "request_id" uuid;
