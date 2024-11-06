ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_performance_category_group" VARCHAR(255) DEFAULT NULL;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_moratorium_type" varchar(50) DEFAULT 'None';

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_moratorium_type" varchar(50) DEFAULT 'None';