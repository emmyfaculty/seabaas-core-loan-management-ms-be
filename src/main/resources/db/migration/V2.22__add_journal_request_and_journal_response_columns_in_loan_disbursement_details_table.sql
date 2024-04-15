-- ALTER TABLE add column journal_request_body

ALTER TABLE "disburse_loan_details"
    add column "journal_request_body" JSONB;

-- ALTER TABLE add column journal_response_body
ALTER TABLE "disburse_loan_details"
    add column "journal_response_body" JSONB;

-- ALTER TABLE add column is_disbursement_success
ALTER TABLE "disburse_loan_details"
    add column "is_disbursement_success" boolean DEFAULT false;
