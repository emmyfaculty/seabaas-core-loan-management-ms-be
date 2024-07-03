
ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_relationship_officer_branch varchar(255);

ALTER TABLE lm_loan_management_request
    ADD COLUMN IF NOT EXISTS lm_bullet_type varchar(255);

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_relationship_officer_branch varchar(255);

ALTER TABLE lm_loan
    ADD COLUMN IF NOT EXISTS lm_bullet_type varchar(255);

