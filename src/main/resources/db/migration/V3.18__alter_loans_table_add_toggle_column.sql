
ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_insider_loan boolean default false;

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_insider_loan boolean default false;
