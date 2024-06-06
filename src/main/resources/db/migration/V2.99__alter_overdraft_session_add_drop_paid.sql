ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_penalty"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_principal_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_interest_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_taxes_and_charges_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_penalty_paid"  numeric(19, 4) DEFAULT 0;
