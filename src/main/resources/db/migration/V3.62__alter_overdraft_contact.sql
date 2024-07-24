ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_penal_rate numeric(18,3);
