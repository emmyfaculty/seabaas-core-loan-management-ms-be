
ALTER TABLE lm_loan
    ALTER COLUMN lm_custom_tenor_duration SET DATA TYPE VARCHAR(255);

ALTER TABLE lm_loan
    ALTER COLUMN lm_tenor_period SET DATA TYPE VARCHAR(255);

ALTER TABLE lm_loan
    ALTER COLUMN lm_grace_period SET DATA TYPE VARCHAR(255);


ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_custom_tenor_duration SET DATA TYPE VARCHAR(255);

ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_tenor_period SET DATA TYPE VARCHAR(255);

ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_grace_period SET DATA TYPE VARCHAR(255);


ALTER TABLE lm_overdraft_contract
    ALTER COLUMN lm_due_date_duration SET DATA TYPE VARCHAR(255);


ALTER TABLE lm_customer_obligor_limit
    ADD COLUMN IF NOT EXISTS lm_justification TEXT;