
alter table "loan_repayment_schedule"
    add column taxes numeric(18,4) default 0.00,
    add column taxes_paid numeric(18,4) default 0.00;