-- Create bulk upload summary table to track batch upload statistics
CREATE TABLE lm_bulk_loan_booking (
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
    lm_date_created TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    lm_date_updated TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_lm_bulk_loan_booking_batch_id ON lm_bulk_loan_booking (lm_batch_id);
CREATE INDEX idx_lm_bulk_loan_booking_status ON lm_bulk_loan_booking (lm_status);
CREATE INDEX idx_lm_bulk_loan_booking_date_created ON lm_bulk_loan_booking (lm_date_created);

-- Add batch_id and upload_file_name columns to lm_loan_upload table
ALTER TABLE lm_loan_upload ADD COLUMN lm_batch_id VARCHAR(100) DEFAULT NULL;
CREATE INDEX idx_lm_loan_upload_batch_id ON lm_loan_upload (lm_batch_id);
