CREATE TABLE lm_audit_log (
    lm_id SERIAL PRIMARY KEY,
    lm_batch_id VARCHAR(100),
    lm_type VARCHAR(50),
    lm_request TEXT,
    lm_response TEXT,
    lm_cob_date DATE,
    lm_date_created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    lm_date_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
