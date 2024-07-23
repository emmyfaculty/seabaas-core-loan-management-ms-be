
ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_is_request boolean DEFAULT true;

ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_modification_request_data TEXT;

UPDATE lm_loan_asset
    SET lm_is_request = false
    WHERE lm_is_request IS NULL;

