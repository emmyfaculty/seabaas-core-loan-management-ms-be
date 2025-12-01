UPDATE lm_loan_repayment_schedule
SET 
    lm_total_outstanding_balance =
          (COALESCE(lm_principal, 0) - COALESCE(lm_principal_paid, 0))
        + (COALESCE(lm_interest_accrued, 0) - COALESCE(lm_interest_paid, 0))
        + (COALESCE(lm_penalty, 0) - COALESCE(lm_penalty_paid, 0)),

    lm_outstanding_interest_balance =
        COALESCE(lm_interest_accrued, 0) - COALESCE(lm_interest_paid, 0),

    lm_outstanding_penalty_balance =
        COALESCE(lm_penalty, 0) - COALESCE(lm_penalty_paid, 0)
WHERE lm_payment_status in('NOT_DUE', 'DUE', 'LATE', 'PARTIALLY_PAID')


ALTER TABLE lm_loan_repayment_schedule
ADD lm_outstanding_interest_balance DECIMAL(19,4) DEFAULT 0.0000,
ADD lm_outstanding_penalty_balance DECIMAL(19,4) DEFAULT 0.0000,
ADD lm_total_outstanding_balance DECIMAL(19,4) DEFAULT 0.0000;


ALTER TABLE "lm_loan_repayment_tracker"
    ADD COLUMN IF NOT EXISTS lm_cob_date VARCHAR(100) DEFAULT NULL;
