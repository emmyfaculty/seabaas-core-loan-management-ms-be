
ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_is_credit_line" BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_is_credit_line" BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_credit_line_id" UUID DEFAULT NULL;

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_credit_line_id" UUID DEFAULT NULL;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_is_loan_contract" BOOLEAN DEFAULT FALSE;

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_is_loan_contract" BOOLEAN DEFAULT FALSE;

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_relationship_officer_email" VARCHAR(255) DEFAULT NULL;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_relationship_officer_email" VARCHAR(255) DEFAULT NULL;