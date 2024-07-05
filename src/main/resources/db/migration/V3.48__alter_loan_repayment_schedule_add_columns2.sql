
ALTER TABLE "lm_loan_repayment_schedule"
    ADD COLUMN IF NOT EXISTS "lm_opening_principal_balance" Double precision;
