ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_transaction_sub_source INTEGER NOT NULL DEFAULT 4;

ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_transaction_sub_source INTEGER NOT NULL DEFAULT 4;

