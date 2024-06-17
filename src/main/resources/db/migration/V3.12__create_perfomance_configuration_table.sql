
create table if not exists "lm_performance_configuration"
(
    lm_id uuid PRIMARY KEY,
    lm_name character varying(100) not null,
    lm_description character varying(100) not null,
    lm_start_dpd integer not null,
    lm_end_dpd integer not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);