-- Drop the index if it exists
DROP INDEX IF EXISTS IX_Loan_LoanAccount;

-- Alter the column to be nullable and not indexable if it exists
ALTER TABLE "loan"
    ALTER COLUMN loan_account DROP DEFAULT,
ALTER COLUMN loan_account DROP NOT NULL;

