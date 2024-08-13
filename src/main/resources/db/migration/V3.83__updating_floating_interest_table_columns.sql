
ALTER TABLE lm_floating_interest_details
    ADD COLUMN IF NOT EXISTS lm_interest_type varchar;
ALTER TABLE lm_floating_interest_details
    DROP COLUMN IF EXISTS lm_product_id,
    DROP COLUMN IF EXISTS lm_product_name,
    DROP COLUMN IF EXISTS lm_offset_rate,
    DROP COLUMN IF EXISTS lm_record_status;

ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_interest_rate_type DROP NOT NULL;

ALTER TABLE lm_loan
    ALTER COLUMN lm_interest_rate_type DROP NOT NULL;
