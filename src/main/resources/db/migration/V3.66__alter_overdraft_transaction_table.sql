
ALTER TABLE lm_overdraft_transaction
    ADD COLUMN IF NOT EXISTS lm_overdraft_contract_id UUID;
;

