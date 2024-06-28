
ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_expiry_date TIMESTAMP;

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_initiated_by_id UUID;

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_initiated_by_name varchar(100);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_approved_by_id UUID;

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_approved_by_name varchar(100);
