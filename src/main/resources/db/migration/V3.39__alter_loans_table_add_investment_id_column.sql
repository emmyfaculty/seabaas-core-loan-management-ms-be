
ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_investment_booking_id uuid;

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_investment_booking_id uuid;

ALTER TABLE lm_loan_asset
    ADD COLUMN IF NOT EXISTS lm_investment_booking_id uuid;
