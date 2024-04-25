alter table "loan"
add column if not exists is_super_user boolean default false;

alter table "loan"
    add column if not exists is_staff boolean default false;
