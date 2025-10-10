ALTER TABLE "lm_loan"
ADD COLUMN lm_penal_rate NUMERIC(19,4) DEFAULT NULL;

ALTER TABLE "lm_loan_management_request"
ADD COLUMN lm_penal_rate NUMERIC(19,4) DEFAULT NULL;N lm_custom_date_range JSONB DEFAULT NULL;



ALTER TABLE "lm_loan_restructuring"
ADD COLUMN IF NOT EXISTS lm_generate_account BOOLEAN;

ALTER TABLE "lm_loan_restructuring"
ALTER COLUMN  lm_generate_account SET DEFAULT true;