
-- Truncate lm_is_notification_enable from the tables since it's no longer required
ALTER TABLE "lm_loan"
   ADD COLUMN IF NOT EXISTS "lm_skip_customer_kyc_validation" BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE "lm_loan_management_request"
    ADD COLUMN IF NOT EXISTS "lm_skip_customer_kyc_validation" BOOLEAN NOT NULL DEFAULT FALSE;
