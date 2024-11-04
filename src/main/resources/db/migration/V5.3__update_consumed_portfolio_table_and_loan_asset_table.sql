ALTER table "lm_consumed_portfolio"
    ADD COLUMN IF NOT EXISTS "lm_status" varchar(50) DEFAULT 'ACTIVE';

UPDATE lm_consumed_portfolio
SET lm_status = 'INACTIVE';


DELETE FROM lm_consumed_portfolio WHERE lm_status = 'INACTIVE';

CREATE INDEX IF NOT EXISTS idx_lm_status
    ON "lm_consumed_portfolio" ("lm_status");

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'unique_status_product_id'
        AND conrelid = 'lm_consumed_portfolio'::regclass
    ) THEN
        ALTER TABLE "lm_consumed_portfolio"
        ADD CONSTRAINT unique_status_product_id
        UNIQUE ("lm_product_id", "lm_status");
    END IF;
END $$;

ALTER TABLE "lm_loan_asset"
    ADD COLUMN IF NOT EXISTS "lm_collateral_expiry_date" timestamp;

