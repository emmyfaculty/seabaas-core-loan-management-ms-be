
-- Truncate lm_is_notification_enable from the tables since it's no longer required
ALTER TABLE "lm_loan"
    DROP COLUMN IF EXISTS "lm_skip_customer_kyc_validation";

ALTER TABLE "lm_loan_management_request"
    DROP COLUMN IF EXISTS "lm_skip_customer_kyc_validation";
