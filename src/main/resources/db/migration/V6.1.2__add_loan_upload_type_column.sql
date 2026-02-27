ALTER TABLE lm_loan_upload
ADD COLUMN lm_loan_upload_type VARCHAR(50) DEFAULT NULL;


ALTER TABLE lm_loan_upload
ADD COLUMN lm_relationship_officer_name VARCHAR(255) DEFAULT NULL,
ADD COLUMN lm_relationship_officer_email VARCHAR(255) DEFAULT NULL;


ALTER TABLE lm_loan_upload
ADD COLUMN lm_loan_type VARCHAR(100) DEFAULT NULL;
