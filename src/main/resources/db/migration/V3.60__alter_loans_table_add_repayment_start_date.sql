
ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_repayment_start_date date;

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_repayment_start_date date;

