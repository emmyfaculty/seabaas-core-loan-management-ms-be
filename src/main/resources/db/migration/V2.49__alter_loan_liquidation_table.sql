
ALTER TABLE "loan_liquidation"
    ADD COLUMN IF NOT EXISTS "total_outstanding_loan_amount" DECIMAL(19, 2) NULL;

ALTER TABLE "loan_liquidation"
    ADD COLUMN IF NOT EXISTS "notify_customer" boolean DEFAULT false NOT NULL;

ALTER TABLE "loan_liquidation"
    ADD COLUMN IF NOT EXISTS "reason" VARCHAR(255);


