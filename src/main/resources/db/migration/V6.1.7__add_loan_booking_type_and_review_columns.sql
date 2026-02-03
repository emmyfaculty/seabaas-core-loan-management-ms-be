ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_loan_booking_type VARCHAR(50);

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_last_modified_by_id UUID;

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_last_modified_by VARCHAR(255);

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_last_modified_date TIMESTAMP WITHOUT TIME ZONE;

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_reviewed_by VARCHAR(255);

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_reviewer_branch VARCHAR(255);

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_reviewed_by_id UUID;

ALTER TABLE lm_bulk_loan_upload_summary
    ADD COLUMN IF NOT EXISTS lm_reviewed_date TIMESTAMP WITHOUT TIME ZONE;


ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_batch_id VARCHAR(150) NULL;

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_loan_booking_type VARCHAR(100) NULL;


-- Create indexes for commonly queried columns
CREATE INDEX idx_lm_bulk_upload_summary_booking_type ON lm_bulk_loan_upload_summary (lm_loan_booking_type);
CREATE INDEX idx_lm_bulk_upload_summary_reviewed_by_id ON lm_bulk_loan_upload_summary (lm_reviewed_by_id);
CREATE INDEX idx_lm_bulk_upload_summary_reviewed_date ON lm_bulk_loan_upload_summary (lm_reviewed_date);
