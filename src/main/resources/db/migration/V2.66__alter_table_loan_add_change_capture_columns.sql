
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "changed_columns" text;
