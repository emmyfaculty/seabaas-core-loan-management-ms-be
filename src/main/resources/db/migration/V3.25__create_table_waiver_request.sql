CREATE TABLE IF NOT EXISTS lm_waiver_request (
    lm_id uuid PRIMARY KEY,
    lm_loan_id UUID NOT NULL,
    lm_request_id UUID NOT NULL,
    lm_new_principal NUMERIC(19, 2),
    lm_new_tenor INTEGER,
    lm_new_interest_rate NUMERIC(5, 2),
    lm_reason TEXT,
    lm_supporting_document TEXT,
    lm_status VARCHAR(50),
    lm_created_at TIMESTAMP WITHOUT TIME ZONE,
    lm_created_by VARCHAR(255),
    lm_created_by_id UUID NOT NULL,
    lm_updated_at TIMESTAMP WITHOUT TIME ZONE,
    lm_updated_by VARCHAR(255),
    lm_updated_by_id UUID,
    lm_request_type VARCHAR(50)
    );

CREATE INDEX idx_lm_waiver_request_loan_id ON lm_waiver_request (lm_loan_id);
CREATE INDEX idx_lm_waiver_request_request_id ON lm_waiver_request (lm_request_id);
