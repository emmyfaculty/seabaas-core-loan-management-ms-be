ALTER TABLE "equity_contribution"
   ADD COLUMN IF NOT EXISTS "deleted_by_id" uuid;