CREATE TABLE lm_loan_upload (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_customer_id UUID NOT NULL,
    lm_acct_no VARCHAR(50) NOT NULL,
    lm_product_purpose VARCHAR(100),
    lm_principal NUMERIC(19, 2),
    lm_interest_rate NUMERIC(10, 4),
    lm_tenor_value INTEGER,
    lm_tenor_period VARCHAR(20),
    lm_is_moratorium_req BOOLEAN,
    lm_moratorium_value INTEGER,
    lm_moratorium_period VARCHAR(20),
    lm_moratorium_duration VARCHAR(50),
    lm_disburse_method VARCHAR(50),
    lm_disburse_acct VARCHAR(50),
    lm_disburse_date VARCHAR(50),
    lm_is_disburse_not_req BOOLEAN,
    lm_repayment_source VARCHAR(50),
    lm_repayment_acct VARCHAR(50),
    lm_equity_contribution INTEGER,
    lm_repayment_frequency VARCHAR(50),
    lm_repayment_pattern VARCHAR(50),
    lm_disbursement_account_source VARCHAR(50),
    lm_interest_accrual_option VARCHAR(50),
    lm_product_id UUID,
    lm_relationship_officer UUID,
    lm_custom_tenor INTEGER,
    lm_custom_tenor_duration VARCHAR(20),
    lm_interest_value_effective_date VARCHAR(50),
    lm_interest_value_scheduled_date VARCHAR(50) DEFAULT NULL,
    lm_bullet_type VARCHAR(50),
    lm_repayment_start_date VARCHAR(50) DEFAULT NULL,
    lm_booking_date  VARCHAR(50) DEFAULT NULL,
    lm_validation_status  VARCHAR(50) DEFAULT NULL,
    lm_failure_reason  TEXT DEFAULT NULL,
    lm_created_at  timestamp without time zone DEFAULT NULL,
    lm_updated_at  timestamp without time zone DEFAULT NULL
);

CREATE INDEX idx_lm_loan_upload_customer_id ON lm_loan_upload (lm_customer_id);
CREATE INDEX idx_lm_loan_upload_product_id ON lm_loan_upload (lm_product_id);
CREATE INDEX idx_lm_loan_upload_relationship_officer ON lm_loan_upload (lm_relationship_officer);
CREATE INDEX idx_lm_loan_upload_acct_no ON lm_loan_upload (lm_acct_no);

ALTER TABLE lm_loan_upload
ALTER COLUMN lm_failure_reason TYPE TEXT;

ALTER TABLE lm_loan_upload
ADD COLUMN lm_end_date timestamp DEFAULT NULL,
ADD COLUMN lm_paid_repayment_count INTEGER DEFAULT NULL;

ALTER TABLE lm_loan_upload
ADD COLUMN lm_loan_account VARCHAR(100) DEFAULT NULL;

ALTER TABLE lm_loan_upload
ADD COLUMN lm_initial_interest_rate NUMERIC(10, 4) DEFAULT NULL;


ALTER TABLE lm_loan_upload
ADD COLUMN lm_initial_interest_rate_duration INTEGER DEFAULT NULL;



