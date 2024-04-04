alter table "loan_repayment_schedule"
add column interest_accrued numeric NULL,
add column fees_accrued numeric NULL,
add column penalty_accrued numeric NULL;
