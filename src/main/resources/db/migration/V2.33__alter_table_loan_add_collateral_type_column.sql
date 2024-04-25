alter table "loan_asset"
    add column if not exists collateral_type varchar(100);
