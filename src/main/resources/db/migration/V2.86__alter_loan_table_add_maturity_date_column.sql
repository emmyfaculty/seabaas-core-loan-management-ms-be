ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS maturity_date timestamp;

ALTER TABLE "loan_management_request"
    ADD COLUMN IF NOT EXISTS maturity_date timestamp;
