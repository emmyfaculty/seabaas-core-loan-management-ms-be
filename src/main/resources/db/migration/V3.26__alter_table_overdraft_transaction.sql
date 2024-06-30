ALTER TABLE lm_overdraft_transaction
    ADD COLUMN IF NOT EXISTS lm_transaction_id UUID;
