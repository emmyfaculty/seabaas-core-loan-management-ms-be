ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "total_penalty"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "total_principal_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "total_interest_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "total_taxes_and_charges_paid"  numeric(19, 4) DEFAULT 0;

ALTER TABLE "overdraft_contract"
    ADD COLUMN IF NOT EXISTS "total_penalty_paid"  numeric(19, 4) DEFAULT 0;
