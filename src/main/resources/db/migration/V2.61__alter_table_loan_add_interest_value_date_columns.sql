
ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS "interest_value_effective_date" varchar(20),
    ADD COLUMN IF NOT EXISTS "interest_value_scheduled_date" timestamp;
