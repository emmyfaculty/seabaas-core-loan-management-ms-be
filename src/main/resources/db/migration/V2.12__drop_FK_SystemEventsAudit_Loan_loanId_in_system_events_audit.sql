alter table "loan"
drop constraint if exists "FK_SystemEventsAudit_Loan_loanId";

alter table "system_events_audit"
drop constraint if exists "FK_SystemEventsAudit_Loan_loanId";
