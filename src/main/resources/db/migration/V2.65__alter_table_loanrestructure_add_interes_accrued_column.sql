
ALTER TABLE "loan_restructuring"
    ADD COLUMN IF NOT EXISTS "total_interest_accrued" numeric(19, 4);

ALTER TABLE "loan_restructuring"
    ADD COLUMN IF NOT EXISTS "total_penalty_accrued" numeric(19, 4);
