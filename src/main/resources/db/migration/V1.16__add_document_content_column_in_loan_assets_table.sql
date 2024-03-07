ALTER TABLE "loan_asset"
    ADD COLUMN document_content text;

ALTER TABLE "loan_asset"
DROP CONSTRAINT IF EXISTS "FK_LoanAsset_Loan_LoanId";

ALTER TABLE "loan_asset"
DROP CONSTRAINT IF EXISTS "FK_LoanAsset_Loan_LoanId";

ALTER TABLE "loan"
    DROP CONSTRAINT IF EXISTS "FK_Loan_Product_ProductId";







