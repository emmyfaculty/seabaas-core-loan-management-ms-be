
-- ALTER TABLE drop column journal_posting_response

ALTER TABLE "disburse_loan_details"
    drop column if exists "journal_posting_response";

-- ALTER TABLE drop column journal_posting_request
ALTER TABLE "disburse_loan_details"
    drop column if exists "journal_posting_request";

-- ALTER TABLE drop column jourrnal_posting_response

ALTER TABLE "disburse_loan_details"
    drop column if exists "jourrnal_posting_response";