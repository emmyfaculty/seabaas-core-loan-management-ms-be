
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "moratorium_expiry_date" TIMESTAMP without time zone;