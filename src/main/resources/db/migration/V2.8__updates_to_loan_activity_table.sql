delete from "loan_activity";
alter table "loan"
drop constraint if exists FK_LoanActivity_Loan_LoanId;

alter table "loan_activity"
drop constraint if exists FK_LoanActivity_Loan_LoanId;
