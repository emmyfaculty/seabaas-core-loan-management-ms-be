ALTER TABLE lm_loan_restructuring
    ADD COLUMN IF NOT EXISTS lm_loan_repayment_frequency VARCHAR(255) DEFAULT NULL;