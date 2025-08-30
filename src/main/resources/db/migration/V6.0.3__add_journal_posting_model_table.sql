ALTER TABLE "lm_loan_repayment_schedule" ADD COLUMN lm_periods_in_days INTEGER DEFAULT 0;
ALTER TABLE "lm_loan_repayment_schedule" ADD COLUMN lm_deferred_interest DECIMAL(19,2) DEFAULT 0.00;
