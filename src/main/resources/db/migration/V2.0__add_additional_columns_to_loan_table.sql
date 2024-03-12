alter table "loan"
    add column running_balance numeric(18,4) default 0.0,
         add column execution_date timestamp,
         add column is_processed boolean default false;
