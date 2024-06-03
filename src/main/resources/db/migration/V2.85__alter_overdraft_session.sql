ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "principal_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "interest_paid"  numeric(19, 4) DEFAULT 0;


ALTER TABLE "overdraft_session"
    ADD COLUMN IF NOT EXISTS "taxes_and_charges_paid"  numeric(19, 4) DEFAULT 0;
