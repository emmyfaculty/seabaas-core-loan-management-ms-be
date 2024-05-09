
ALTER TABLE "corporate_loans"
    ADD COLUMN IF NOT EXISTS "is_tranches_enabled" BOOLEAN DEFAULT FALSE NOT NULL;