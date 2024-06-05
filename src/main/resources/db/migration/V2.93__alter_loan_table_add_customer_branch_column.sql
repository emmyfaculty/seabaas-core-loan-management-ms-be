ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS customer_branch varchar(100);

ALTER TABLE "loan_management_request"
    ADD COLUMN IF NOT EXISTS customer_branch varchar(100);
