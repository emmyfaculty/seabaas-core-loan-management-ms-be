ALTER TABLE lm_loan_asset
DROP COLUMN lm_asset_id,
    DROP COLUMN lm_file_name,
    DROP COLUMN lm_address,
    DROP COLUMN lm_asset_name,
    DROP COLUMN lm_document_content,
    DROP COLUMN lm_collateral_id,
    DROP COLUMN lm_collateral_type;

ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_document_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS lm_document_id UUID,
    ADD COLUMN IF NOT EXISTS lm_description TEXT,
    ADD COLUMN IF NOT EXISTS lm_investment_booking_id UUID,
    ADD COLUMN IF NOT EXISTS lm_is_cash_collateral BOOLEAN,
    ADD COLUMN IF NOT EXISTS lm_document_reference_id UUID;
