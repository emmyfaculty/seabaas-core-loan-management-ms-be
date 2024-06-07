ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_penalty";

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_principal_paid";

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_interest_paid";

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_taxes_and_charges_paid";

ALTER TABLE "overdraft_session"
    DROP COLUMN IF EXISTS "total_penalty_paid";
