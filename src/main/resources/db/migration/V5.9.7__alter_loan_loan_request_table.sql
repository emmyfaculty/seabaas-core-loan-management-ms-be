ALTER TABLE lm_loan ADD COLUMN lm_originating_staff VARCHAR(50) DEFAULT NULL;
ALTER TABLE lm_loan ADD COLUMN lm_originating_branch VARCHAR(255) DEFAULT NULL;

ALTER TABLE lm_loan_management_request ADD COLUMN lm_originating_staff VARCHAR(50) DEFAULT NULL;
ALTER TABLE lm_loan_management_request ADD COLUMN lm_originating_branch VARCHAR(255) DEFAULT NULL;
