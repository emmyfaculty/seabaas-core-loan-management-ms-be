
ALTER TABLE "lm_loan"
ADD COLUMN IF NOT EXISTS is_suspense_account BOOLEAN;

ALTER TABLE "lm_loan_management_request"
ADD COLUMN IF NOT EXISTS is_suspense_account BOOLEAN;



ALTER TABLE public."lm_loan"
ALTER COLUMN  is_suspense_account SET DEFAULT false;

ALTER TABLE public."lm_loan_management_request"
ALTER COLUMN  is_suspense_account SET DEFAULT false;


ALTER TABLE "lm_loan"
ADD COLUMN IF NOT EXISTS suspense_account VARCHAR(100) DEFAULT NULL;

ALTER TABLE "lm_loan_management_request"
ADD COLUMN IF NOT EXISTS suspense_account VARCHAR(100) DEFAULT NULL;