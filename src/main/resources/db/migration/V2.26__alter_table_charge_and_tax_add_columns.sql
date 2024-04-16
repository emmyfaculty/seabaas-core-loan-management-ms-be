-- drop column name 'chargeTaxPenaltyId'
AlTER TABLE "charge_and_tax"
   DROP COLUMN if exists "chargeTaxPenaltyId";

ALTER TABLE "charge_and_tax"
   ADD column if not exists "charge_tax_request_json" jsonB;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "charge_tax_response_json" jsonB;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "is_journal_posted" boolean;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "loan_id" uuid;