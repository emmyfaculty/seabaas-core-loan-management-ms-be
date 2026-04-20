CREATE TABLE lm_loan_interest_upload (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_batch_id VARCHAR(100),
    lm_acct_no VARCHAR(50),
    lm_rate NUMERIC(19,4),
    lm_new_rate NUMERIC(19,4),

    lm_customer_id VARCHAR(255),
    lm_customer_name VARCHAR(255),
    lm_customer_number VARCHAR(255),
    lm_status VARCHAR(50),

    lm_is_valid BOOLEAN DEFAULT FALSE,
    lm_message VARCHAR(20),
    lm_reason VARCHAR(2000),
    lm_is_processed BOOLEAN DEFAULT FALSE,

    lm_created_by VARCHAR(100),
    lm_created_by_id UUID,
    lm_date_created TIMESTAMP,

    lm_last_modified_by_id UUID,
    lm_last_modified_by VARCHAR(100),
    lm_last_modified_date TIMESTAMP,

    lm_reviewed_by VARCHAR(100),
    lm_reviewed_by_id UUID,
    lm_reviewed_date TIMESTAMP,

    lm_is_deleted BOOLEAN DEFAULT FALSE,
    lm_deleted_date TIMESTAMP,
    lm_deleted_by_id UUID,
    lm_delete_by VARCHAR(100),

    lm_request_status VARCHAR(50),
    lm_application_stage VARCHAR(50),
    lm_reviewer_branch VARCHAR(100),
    lm_reviewer VARCHAR(100),
    lm_reviewer_comment TEXT
);
CREATE INDEX idx_lm_upload_batch_id ON lm_loan_interest_upload(lm_batch_id);
CREATE INDEX idx_lm_upload_batch_valid ON lm_loan_interest_upload(lm_batch_id, lm_is_valid);
CREATE INDEX idx_lm_upload_processed ON lm_loan_interest_upload(lm_batch_id, lm_is_processed);
CREATE INDEX idx_lm_request_status ON lm_loan_interest_upload(lm_request_status);
CREATE INDEX idx_lm_batch_status ON lm_loan_interest_upload(lm_batch_id, lm_request_status);
CREATE INDEX idx_lm_is_deleted ON lm_loan_interest_upload(lm_is_deleted);