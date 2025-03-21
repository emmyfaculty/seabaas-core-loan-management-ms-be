ALTER TABLE lm_loan ADD COLUMN lm_originating_staff VARCHAR(50) NOT NULL;
ALTER TABLE lm_loan ADD COLUMN lm_originating_branch VARCHAR(255) NOT NULL;


ALTER TABLE lm_loan_management_request ADD COLUMN lm_originating_staff VARCHAR(50) NOT NULL;
ALTER TABLE lm_loan_management_request ADD COLUMN lm_originating_branch VARCHAR(255) NOT NULL;
