-- Create bulk upload summary table to track batch upload statistics
CREATE TABLE lm_loan_bulk_upload_summary (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_batch_id VARCHAR(100) NOT NULL UNIQUE,
    lm_total_count INTEGER DEFAULT 0,
    lm_successful_count INTEGER DEFAULT 0,
    lm_failed_count INTEGER DEFAULT 0,
    lm_total_amount NUMERIC(19, 2) DEFAULT 0,
    lm_status VARCHAR(50) NOT NULL,
    lm_loan_type VARCHAR(50),
    lm_file_name VARCHAR(255),
    lm_file_id VARCHAR(255),
    lm_upload_file_name VARCHAR(255),
    lm_file_url TEXT,
    lm_created_by VARCHAR(255),
    lm_date_created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    lm_date_updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_lm_loan_bulk_upload_summary_batch_id ON lm_loan_bulk_upload_summary (lm_batch_id);
CREATE INDEX idx_lm_loan_bulk_upload_summary_status ON lm_loan_bulk_upload_summary (lm_status);
CREATE INDEX idx_lm_lm_loan_bulk_upload_summary_date_created_at ON lm_loan_bulk_upload_summary (lm_date_created_at);

-- Add batch_id and upload_file_name columns to lm_loan_upload table
ALTER TABLE lm_loan_upload ADD COLUMN lm_batch_id VARCHAR(100) DEFAULT NULL;
CREATE INDEX idx_lm_loan_upload_batch_id ON lm_loan_upload (lm_batch_id);
