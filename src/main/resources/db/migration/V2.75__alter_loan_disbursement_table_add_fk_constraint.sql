
ALTER TABLE "loan_disbursements"
    ADD CONSTRAINT "fk_Loan_LoanID" FOREIGN KEY("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;