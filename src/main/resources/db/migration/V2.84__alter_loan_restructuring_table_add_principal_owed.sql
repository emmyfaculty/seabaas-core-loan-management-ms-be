ALTER TABLE "loan_restructuring"
    ADD COLUMN IF NOT EXISTS "total_principal_owed" numeric(19, 4) NOT NULL;