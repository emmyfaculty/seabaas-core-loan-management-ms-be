ALTER TABLE "loan_restructuring"
    ADD COLUMN IF NOT EXISTS "loan_request_id" uuid;

ALTER TABLE loan_restructuring
    ALTER COLUMN loan_id DROP NOT NULL;
