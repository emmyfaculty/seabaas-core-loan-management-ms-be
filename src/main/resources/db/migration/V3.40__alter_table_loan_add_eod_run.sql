
ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_last_eod_run timestamp without time zone;