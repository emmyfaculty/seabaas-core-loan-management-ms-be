ALTER TABLE lm_loan_repayment_schedule
ADD COLUMN IF NOT EXISTS lm_loan_status VARCHAR(100) DEFAULT NULL;

COMMENT ON COLUMN lm_loan_repayment_schedule.lm_loan_status
IS 'Loan status of repayment schedule';

ALTER TABLE public.lm_loan_repayment_schedule
ALTER COLUMN lm_payment_status DROP NOT NULL;