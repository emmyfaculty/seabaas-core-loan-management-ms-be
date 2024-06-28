
ALTER TABLE lm_eod_record
    DROP COLUMN lm_expiry_date CASCADE;

ALTER TABLE lm_eod_record
    DROP COLUMN lm_initiated_by_id CASCADE;

ALTER TABLE lm_eod_record
    DROP COLUMN lm_initiated_by_name CASCADE;

ALTER TABLE lm_eod_record
    DROP COLUMN lm_approved_by_id CASCADE;

ALTER TABLE lm_eod_record
    DROP COLUMN lm_approved_by_name CASCADE;