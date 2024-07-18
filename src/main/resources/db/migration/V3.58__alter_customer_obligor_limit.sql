ALTER TABLE "lm_customer_obligor_limit"
    ADD COLUMN IF NOT EXISTS "lm_justification" TEXT;

ALTER TABLE "lm_customer_group_obligor_limit"
    ADD COLUMN IF NOT EXISTS "lm_justification" TEXT;