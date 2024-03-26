alter table "loan"
add column is_request boolean default true,
add column is_record boolean default false;
