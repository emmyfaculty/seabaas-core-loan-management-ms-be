
ALTER TABLE "lm_charge_applicable_tax"
    ADD COLUMN IF NOT EXISTS "lm_is_deleted" BOOLEAN DEFAULT FALSE;

ALTER TABLE "lm_charge_impacted_ledger"
    ADD COLUMN IF NOT EXISTS "lm_is_deleted" BOOLEAN DEFAULT FALSE;

ALTER TABLE "lm_charge"
    ADD COLUMN IF NOT EXISTS "lm_is_deleted" BOOLEAN DEFAULT FALSE;

ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_is_deleted" BOOLEAN DEFAULT FALSE;