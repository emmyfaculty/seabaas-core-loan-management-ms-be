-- Create document upload table to store document upload responses from DMS
CREATE TABLE lm_document_upload (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_document_id VARCHAR(255),
    lm_key VARCHAR(500),
    lm_file_name VARCHAR(255),
    lm_original_filename VARCHAR(255),
    lm_document_type VARCHAR(100),
    lm_upload_type VARCHAR(100),
    lm_provider_id VARCHAR(255),
    lm_provider_name VARCHAR(100),
    lm_service_name VARCHAR(100),
    lm_url VARCHAR(2000),
    lm_blob_string TEXT,
    lm_success BOOLEAN DEFAULT TRUE,
    lm_message VARCHAR(500),
    lm_tenant_id VARCHAR(255),
    lm_created_by VARCHAR(255),
    lm_created_by_id UUID,
    lm_date_created TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for better query performance
CREATE INDEX idx_lm_document_upload_document_id ON lm_document_upload (lm_document_id);
CREATE INDEX idx_lm_document_upload_service_name ON lm_document_upload (lm_service_name);
CREATE INDEX idx_lm_document_upload_document_type ON lm_document_upload (lm_document_type);
CREATE INDEX idx_lm_document_upload_upload_type ON lm_document_upload (lm_upload_type);
CREATE INDEX idx_lm_document_upload_created_by_id ON lm_document_upload (lm_created_by_id);
CREATE INDEX idx_lm_document_upload_date_created ON lm_document_upload (lm_date_created);
