
create table if not exists "lm_eod_repayment_record"
(
    lm_id uuid PRIMARY KEY,
    lm_loan_id uuid not null,
    lm_repayment_schedule_id uuid not null,
    lm_repayment_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_amount double precision,
    lm_status character varying(100) not null,
    lm_message text
);

create table if not exists "lm_eod_accural_record"
(
    lm_id uuid PRIMARY KEY,
    lm_loan_id uuid not null,
    lm_repayment_schedule_id uuid not null,
    lm_accural_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_amount double precision,
    lm_status character varying(100) not null,
    lm_message text
);

