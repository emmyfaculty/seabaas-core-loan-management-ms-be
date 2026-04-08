ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_tranche_repayment_strategy VARCHAR(100);

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_tranche_repayment_strategy VARCHAR(100);
