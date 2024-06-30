
ALTER TABLE lm_eod_record
    DROP COLUMN IF EXISTS lm_expiry_date CASCADE;

ALTER TABLE lm_eod_record
     DROP COLUMN IF EXISTS lm_initiated_by_id CASCADE;

ALTER TABLE lm_eod_record
     DROP COLUMN IF EXISTS lm_initiated_by_name CASCADE;

ALTER TABLE lm_eod_record
    DROP COLUMN IF EXISTS lm_approved_by_id CASCADE;

ALTER TABLE lm_eod_record
     DROP COLUMN IF EXISTS lm_approved_by_name CASCADE;
