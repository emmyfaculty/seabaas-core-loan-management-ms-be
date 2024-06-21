
ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_value_date timestamp;

ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_value_date timestamp;
