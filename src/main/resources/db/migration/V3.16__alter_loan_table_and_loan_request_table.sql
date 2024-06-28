
ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_crms_code varchar(100);

ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_crms_code varchar(100);
