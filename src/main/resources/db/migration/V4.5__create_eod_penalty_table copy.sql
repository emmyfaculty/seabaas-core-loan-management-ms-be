
create table if not exists "lm_eod_penalty_record"
(
    lm_id uuid PRIMARY KEY,
    lm_loan_id uuid not null,
    lm_repayment_schedule_id uuid not null,
    lm_accural_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_penalty_principal double precision,
    lm_penal_rate double precision,
    lm_dpd integer,
    lm_penalty double precision,
    lm_status character varying(100) not null,
    lm_message text
);

