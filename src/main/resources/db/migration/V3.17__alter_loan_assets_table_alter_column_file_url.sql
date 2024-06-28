
ALTER TABLE lm_loan_asset
    ALTER COLUMN lm_file_url TYPE text;

ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_link_expiry_time numeric;
