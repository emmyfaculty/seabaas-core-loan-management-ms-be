
ALTER TABLE "lm_loan_management_request"
   ADD COLUMN IF NOT EXISTS "lm_applicable_tranch_method" VARCHAR(50);

ALTER TABLE "lm_loan"
   ADD COLUMN IF NOT EXISTS "lm_applicable_tranch_method" VARCHAR(50);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_applicable_tranch_method" VARCHAR(100);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_tranch_frequency" VARCHAR(50);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_tranch_tenor_value" INTEGER DEFAULT 0;

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_tranch_tenor_period" VARCHAR(50);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_custom_tranch_interval_value" INTEGER;

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_custom_tranch_interval_period" VARCHAR(50);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_tranch_status" VARCHAR(50);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_reviewed_by" VARCHAR(255);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_reviewer_comment" VARCHAR(255);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_reviewer_branch" VARCHAR(100);

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_tranch_tenor_value" INTEGER DEFAULT 0;

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_custom_tranch_interval_value" INTEGER DEFAULT 0;

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_reviewed_by_id" uuid;

ALTER TABLE "lm_loan_disbursements"
   ADD COLUMN IF NOT EXISTS "lm_reviewed_date" TIMESTAMP WITHOUT TIME ZONE;
