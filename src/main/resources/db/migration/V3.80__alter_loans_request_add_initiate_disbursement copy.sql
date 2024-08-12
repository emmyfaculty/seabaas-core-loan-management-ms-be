ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_initiate_disbursement boolean DEFAULT true;
