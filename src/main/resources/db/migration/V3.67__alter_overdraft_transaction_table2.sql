
ALTER TABLE lm_overdraft_transaction
    ADD COLUMN IF NOT EXISTS lm_principal_balance numeric(18,3);
