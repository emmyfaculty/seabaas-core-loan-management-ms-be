
ALTER TABLE "lm_loan_repayment_schedule"
    ADD COLUMN IF NOT EXISTS "lm_date_fully_paid" timestamp without time zone;