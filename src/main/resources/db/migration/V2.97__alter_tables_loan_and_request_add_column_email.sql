
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "email" character varying(100);

ALTER TABLE "loan_management_request"
    ADD COLUMN IF NOT EXISTS "emails" character varying(100);