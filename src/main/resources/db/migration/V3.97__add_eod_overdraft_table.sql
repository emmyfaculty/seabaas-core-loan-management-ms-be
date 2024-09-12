
create table if not exists "lm_eod_overdraft_record"
(
    lm_id uuid PRIMARY KEY,
    lm_overdraft_contract_id uuid not null,
    lm_accural_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_amount double precision,
    lm_status character varying(100) not null,
    lm_message text
);

