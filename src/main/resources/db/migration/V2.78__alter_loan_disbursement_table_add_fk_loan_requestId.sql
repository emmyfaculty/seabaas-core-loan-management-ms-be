ALTER TABLE "loan_disbursements"
    DROP CONSTRAINT IF EXISTS fk_Loan_LoanID cascade;


ALTER TABLE "loan_disbursements"
    DROP CONSTRAINT IF EXISTS fk_loanRequest_id cascade;

ALTER TABLE "loan_disbursements"
    ADD COLUMN IF NOT EXISTS "request_id" uuid;

ALTER TABLE "loan_disbursements"
    ADD CONSTRAINT "fk_loanRequest_id" FOREIGN KEY ("request_id") REFERENCES "loan_management_request"("id") ON DELETE CASCADE;

ALTER TABLE "loan_disbursements"
    ALTER COLUMN "loan_id" DROP NOT NULL;

ALTER TABLE "charge_and_tax"
    ADD COLUMN IF NOT EXISTS "request_id" uuid;

ALTER TABLE "charge_and_tax"
    ADD CONSTRAINT "fk_loan_manage_Request_id" FOREIGN KEY ("request_id") REFERENCES "loan_management_request"("id") ON DELETE CASCADE;

ALTER TABLE "equity_contribution"
    ADD COLUMN IF NOT EXISTS "request_id" uuid;

ALTER TABLE "equity_contribution"
    ADD CONSTRAINT "fk_loan_manage_Request_id" FOREIGN KEY ("request_id") REFERENCES "loan_management_request"("id") ON DELETE CASCADE;

