
ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_customer_number" VARCHAR(150);

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_customer_number" VARCHAR(150);