
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "loan_request_type" character varying(50) DEFAULT 'BOOKING';

ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "disburse_amount" numeric(19, 4);

UPDATE "loan"
SET "loan_request_type" = 'BOOKING'
WHERE "loan_request_type" IS NULL;
