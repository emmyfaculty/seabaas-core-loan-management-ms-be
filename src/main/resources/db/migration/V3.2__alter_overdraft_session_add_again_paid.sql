ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "penalty"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "penalty_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "date_updated"  timestamp DEFAULT now();
