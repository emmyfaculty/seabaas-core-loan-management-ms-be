CREATE TABLE IF NOT EXISTS lm_additional_facility_details (
        lm_id UUID PRIMARY KEY,
        lm_relationship_type VARCHAR(255),
        lm_legal_status VARCHAR(255),
        lm_sub_sector VARCHAR(255),
        lm_business_lines VARCHAR(255),
        lm_request_id UUID,
        lm_loan_id UUID
);

-- Create an index on the lm_loan_id column
CREATE INDEX IF NOT EXISTS idx_lm_additional_facility_details_loan_id ON lm_additional_facility_details (lm_loan_id);

-- Create an index on the lm_request_id column
CREATE INDEX IF NOT EXISTS idx_lm_additional_facility_details_request_id ON lm_additional_facility_details (lm_request_id);

