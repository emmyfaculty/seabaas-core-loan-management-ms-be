ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_overdraft_rollover_specification VARCHAR(255) DEFAULT NULL;

ALTER TABLE lm_overdraft_contract
    DROP COLUMN IF EXISTS lm_enable_auto_rollover;

ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_last_rollover_date TIMESTAMP DEFAULT NULL;

ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_last_rollover_reason VARCHAR(255) DEFAULT NULL;

