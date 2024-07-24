
ALTER TABLE lm_overdraft_session
    ADD COLUMN IF NOT EXISTS lm_last_eod_date timestamp without time zone ;
