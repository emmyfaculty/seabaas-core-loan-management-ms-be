alter table "loan"
add column IF NOT EXISTS customer_branch varchar(500),
      add column IF NOT EXISTS approver_branch varchar(500),
      add column IF NOT EXISTS approver varchar(500),
    add column IF NOT EXISTS is_draft boolean default false;
