ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_enable_auto_rollover BOOLEAN NOT NULL DEFAULT FALSE;
