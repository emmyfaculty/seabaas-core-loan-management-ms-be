ALTER TABLE lm_loan_management_request ALTER COLUMN lm_originating_staff DROP NOT NULL;
ALTER TABLE lm_loan_management_request ALTER COLUMN lm_originating_branch DROP NOT NULL;
ALTER TABLE lm_loan ALTER COLUMN lm_originating_staff DROP NOT NULL;
ALTER TABLE lm_loan ALTER COLUMN lm_originating_branch DROP NOT NULL;