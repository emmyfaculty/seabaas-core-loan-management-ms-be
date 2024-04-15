alter table "loan"
add column if not exists picked varchar(20) default 'N';

alter table "loan"
    add column if not exists disbursed varchar(20) default 'N';

alter table "loan"
    add column if not exists picked_date_time varchar(50);

alter table "loan"
    add column if not exists retry_count numeric default 0;

alter table "loan"
    add column if not exists next_retry_time numeric default 0;
