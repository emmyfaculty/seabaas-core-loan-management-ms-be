
ALTER TABLE "loan_request"
    ADD COLUMN IF NOT EXISTS "tranches" jsonB;