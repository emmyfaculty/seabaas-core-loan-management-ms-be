
ALTER TABLE "loan_management_request"
    ADD COLUMN IF NOT EXISTS "tranches" jsonB;
