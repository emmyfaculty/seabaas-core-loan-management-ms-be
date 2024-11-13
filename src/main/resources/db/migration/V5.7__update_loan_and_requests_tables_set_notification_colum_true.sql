

UPDATE lm_loan AS loan SET lm_is_disburse_not_req = TRUE
WHERE loan.lm_status NOT IN ('CLOSED_REJECTED', 'CLOSED_PAID_OFF', 'CLOSED_WRITTEN_OFF');

UPDATE lm_loan_management_request AS request SET lm_is_disburse_not_req = TRUE
WHERE request.lm_status NOT IN ('CLOSED_REJECTED', 'CLOSED_PAID_OFF', 'CLOSED_WRITTEN_OFF');

-- Truncate lm_is_notification_enable from the tables since it's no longer required
ALTER TABLE "lm_loan"
    DROP COLUMN IF EXISTS "lm_is_notification_enabled";

ALTER TABLE "lm_loan_management_request"
    DROP COLUMN IF EXISTS "lm_is_notification_enabled";
