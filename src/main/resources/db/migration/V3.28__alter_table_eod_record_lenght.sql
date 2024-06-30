
ALTER TABLE lm_eod_record
    ALTER COLUMN lm_interest_accural_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_performance_classification_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_penalty_accural_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_principal_repayment_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_interest_repayment_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_penalty_repayment_status type text;

ALTER TABLE lm_eod_record
    ALTER COLUMN lm_charges_repayment_status type text;
