CREATE TABLE IF NOT EXISTS lm_journal_posting_model (
    lm_id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    lm_request_id VARCHAR(255),
    lm_transaction_id VARCHAR(255),
    lm_transaction_type VARCHAR(255),
    lm_initiatedby_branch_code VARCHAR(100),
    lm_approved_branchcode VARCHAR(100),
    lm_debit_account_number VARCHAR(100),
    lm_debit_narration VARCHAR(500),
    lm_loan_id UUID,
    lm_loan_account VARCHAR(100),
    lm_debit_amount NUMERIC(19, 2),
    lm_credit_account_number VARCHAR(100),
    lm_credit_narration VARCHAR(500),
    lm_currency VARCHAR(10),
    lm_credit_amount NUMERIC(19, 2),
    lm_credit_loan_contract_id VARCHAR(100),
    lm_response_message TEXT,
    lm_response_code VARCHAR(100),
    lm_request_description TEXT,
    lm_payment_status VARCHAR(100),
    lm_cob_date VARCHAR(20),
    lm_is_deleted BOOLEAN DEFAULT FALSE,
    lm_initiated_date VARCHAR(50),
    lm_value_date VARCHAR(50),
    lm_created_at TIMESTAMP,
    lm_updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_journal_posting_loan_account ON lm_journal_posting_model (lm_loan_account);
CREATE INDEX IF NOT EXISTS idx_journal_posting_transaction_type ON lm_journal_posting_model (lm_transaction_type);