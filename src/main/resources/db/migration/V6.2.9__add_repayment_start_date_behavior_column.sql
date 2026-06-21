ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_repayment_start_date_behavior VARCHAR(20) DEFAULT 'DEFAULT';
