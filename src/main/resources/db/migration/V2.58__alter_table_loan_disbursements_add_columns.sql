
ALTER TABLE "loan_disbursements"
    ADD COLUMN IF NOT EXISTS "status" character varying(20);
----------------
ALTER TABLE "loan_disbursements"
    ADD COLUMN IF NOT EXISTS "amount" numeric(18,4);
---------------
ALTER TABLE "loan_disbursements"
    ALTER COLUMN "scheduled_disbursement_date" DROP NOT NULL;
-------------------
ALTER TABLE "loan_disbursements"
    ADD COLUMN IF NOT EXISTS "tranch_id" integer not null;
---------------
ALTER TABLE "loan_disbursements"
    ADD COLUMN IF NOT EXISTS "disburse_methd" character varying(100);
---------------