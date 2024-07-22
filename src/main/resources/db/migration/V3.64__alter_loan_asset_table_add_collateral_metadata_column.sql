ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_collateral_metadata text;
