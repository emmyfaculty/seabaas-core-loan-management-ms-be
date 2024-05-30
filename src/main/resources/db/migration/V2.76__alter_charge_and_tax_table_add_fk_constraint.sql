
ALTER TABLE "charge_and_tax"
    ADD COLUMN IF NOT EXISTS "loan_id" uuid;

ALTER TABLE "charge_and_tax"
    ADD CONSTRAINT "fk_Loan_LoanID" FOREIGN KEY("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;