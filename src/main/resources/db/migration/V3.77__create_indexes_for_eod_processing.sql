

CREATE INDEX IF NOT EXISTS idx_lm_loan_lm_status ON lm_loan (lm_status);

CREATE INDEX IF NOT EXISTS idx_lm_loan_repayment_schedule_lm_payment_status ON lm_loan_repayment_schedule (lm_payment_status);
