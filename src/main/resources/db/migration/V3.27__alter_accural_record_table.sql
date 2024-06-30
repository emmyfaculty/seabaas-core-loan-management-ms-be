alter table lm_accural_record
    add column IF NOT EXISTS lm_accural_date timestamp without time zone;

alter table lm_accural_record
    add column IF NOT EXISTS lm_amount double precision;

alter table lm_accural_record
    add column IF NOT EXISTS lm_type character varying(100);

alter table lm_accural_record
    drop column IF EXISTS lm_start_dpd;

alter table lm_accural_record
    drop column IF EXISTS lm_end_dpd;

alter table lm_accural_record
    drop column IF EXISTS lm_date_created;

alter table lm_accural_record
    alter column lm_loan_id type uuid using lm_loan_id::uuid;
    