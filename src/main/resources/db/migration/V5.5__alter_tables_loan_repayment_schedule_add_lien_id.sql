ALTER TABLE "lm_loan_repayment_schedule"
    ADD COLUMN IF NOT EXISTS "lm_lien_id" UUID DEFAULT NULL;

