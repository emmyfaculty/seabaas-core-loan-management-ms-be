
ALTER TABLE "lm_loan_asset"
    ALTER COLUMN lm_asset_value DROP NOT NULL;

ALTER TABLE "lm_loan_asset"
    ALTER COLUMN lm_file_url DROP NOT NULL;
