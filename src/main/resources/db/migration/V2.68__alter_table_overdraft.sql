
ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "due_date_duration" varchar(100);

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "due_date_duration_value" integer;

