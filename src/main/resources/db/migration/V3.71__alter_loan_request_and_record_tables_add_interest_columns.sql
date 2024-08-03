ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_interest_rate_type VARCHAR(50) NOT NULL DEFAULT 'FIXED',
    ADD COLUMN IF NOT EXISTS lm_base_interest_rate NUMERIC(10, 2) DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS lm_interest_rate_spread NUMERIC(10, 2) DEFAULT 0.00;

ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_interest_rate_type VARCHAR(50) NOT NULL DEFAULT 'FIXED',
    ADD COLUMN IF NOT EXISTS lm_base_interest_rate NUMERIC(10, 2) DEFAULT 0.00,
    ADD COLUMN IF NOT EXISTS lm_interest_rate_spread NUMERIC(10, 2) DEFAULT 0.00;
