ALTER TABLE "loan_liquidation"
    ADD COLUMN IF NOT EXISTS "loan_request_id" uuid;