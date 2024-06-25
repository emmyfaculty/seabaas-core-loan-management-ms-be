
ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_interest_accural_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_performance_classification_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_penalty_accural_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_principal_repayment_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_interest_repayment_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_penalty_repayment_status varchar(50);

ALTER TABLE lm_eod_record
    ADD COLUMN IF NOT EXISTS lm_charges_repayment_status varchar(50);
