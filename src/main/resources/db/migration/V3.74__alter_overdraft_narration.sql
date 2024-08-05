ALTER TABLE lm_overdraft_transaction
    ADD COLUMN IF NOT EXISTS lm_narration VARCHAR(255) DEFAULT NULL;


