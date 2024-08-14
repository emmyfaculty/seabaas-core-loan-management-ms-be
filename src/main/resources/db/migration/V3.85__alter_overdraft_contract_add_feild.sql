
ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_tenor_date TIMESTAMP DEFAULT NULL;


ALTER TABLE lm_overdraft_contract
    ADD COLUMN IF NOT EXISTS lm_last_capitalization_date TIMESTAMP DEFAULT NULL;


