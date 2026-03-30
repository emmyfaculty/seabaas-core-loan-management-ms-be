CREATE TABLE lm_bulk_loan_liquidation_request (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_batch_id VARCHAR(255) NOT NULL,
    lm_loan_id VARCHAR(100),
    lm_loan_account VARCHAR(50),
    lm_customer_id VARCHAR(100),
    lm_customer_name VARCHAR(500),
    lm_customer_number VARCHAR(100),
    lm_loan_type VARCHAR(100),
    lm_product_name VARCHAR(255),
    lm_total_outstanding_principal_amount DECIMAL(19, 4),
    lm_total_outstanding_interest_amount DECIMAL(19, 4),
    lm_total_outstanding_amount DECIMAL(19, 4),
    lm_liquidation_type VARCHAR(100),
    lm_liquidation_amount DECIMAL(19, 4),
    lm_liquidation_justification TEXT,
    lm_notify_customer BOOLEAN DEFAULT FALSE,
    lm_status VARCHAR(100),
    lm_status_description TEXT,
    lm_is_deleted BOOLEAN DEFAULT FALSE,
    lm_created_by VARCHAR(255),
    lm_created_by_id VARCHAR(100),
    lm_date_created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    lm_date_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_lm_bulk_loan_liquidation_request_batch_id ON lm_bulk_loan_liquidation_request (lm_batch_id);
CREATE INDEX idx_lm_bulk_loan_liquidation_request_loan_id ON lm_bulk_loan_liquidation_request (lm_loan_id);
CREATE INDEX idx_lm_bulk_loan_liquidation_request_status ON lm_bulk_loan_liquidation_request (lm_status);



ALTER TABLE lm_bulk_loan_liquidation_request
    ADD COLUMN IF NOT EXISTS lm_currency VARCHAR(10);
