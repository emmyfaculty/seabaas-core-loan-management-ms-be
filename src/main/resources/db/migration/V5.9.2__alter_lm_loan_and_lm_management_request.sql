ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_relationship_officer_code” VARCHAR(255) DEFAULT NULL;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_relationship_officer_code” VARCHAR(255) DEFAULT NULL;
