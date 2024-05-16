
ALTER TABLE "charge_and_tax"
   ADD COLUMN IF NOT EXISTS "disburse_tranch_id" UUID;