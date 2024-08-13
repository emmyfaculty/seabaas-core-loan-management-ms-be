CREATE TABLE IF NOT EXISTS lm_supporting_documents (
    lm_id uuid PRIMARY KEY,
    lm_loan_id UUID NOT NULL,
    lm_request_id UUID NOT NULL,
    lm_url TEXT,
    lm_file_name VARCHAR(455),
    lm_document_reference_id UUID,
    lm_status VARCHAR(50),
    lm_created_at TIMESTAMP WITHOUT TIME ZONE,
    lm_created_by VARCHAR(255),
    lm_created_by_id UUID NOT NULL,
    lm_updated_at TIMESTAMP WITHOUT TIME ZONE,
    lm_updated_by VARCHAR(255),
    lm_updated_by_id UUID,
    lm_request_type VARCHAR(50)
    );

CREATE INDEX idx_lm_supporting_documents_loan_id ON lm_supporting_documents (lm_loan_id);
CREATE INDEX idx_lm_supporting_documents_request_id ON lm_supporting_documents (lm_request_id);