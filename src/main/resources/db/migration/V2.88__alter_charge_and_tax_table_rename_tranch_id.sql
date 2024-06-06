
ALTER TABLE "charge_and_tax"
   RENAME COLUMN "tranch_id" TO "disbursement_id";

ALTER TABLE "charge_and_tax"
   ADD CONSTRAINT IF NOT EXISTS "FK_Loan_Disbursement_id" FOREIGN KEY("disbursement_id") REFERENCES "loan_disbursements"("id")
   ON UPDATE NO ACTION ON DELETE CASCADE;