-- drop column name 'charge_tax_penalty_id'
AlTER TABLE "charge_and_tax"
   DROP COLUMN if exists "charge_tax_penalty_id";

-- drop column name 'charge_tax_json'
AlTER TABLE "charge_and_tax"
   DROP COLUMN if exists "charge_tax_json";

ALTER TABLE "charge_and_tax"
   ADD column if not exists "charge_tax_request_json" jsonB;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "charge_tax_response_json" jsonB;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "is_journal_posted" boolean;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "loan_id" uuid;

ALTER TABLE "charge_and_tax"
   ALTER COLUMN "created_by_id" SET DATA TYPE uuid;

ALTER TABLE "charge_and_tax"
   ALTER COLUMN "deleted_by_id" SET DATA TYPE uuid;

ALTER TABLE "charge_and_tax"
   ALTER COLUMN "last_modified_by_id" SET DATA TYPE uuid;

ALTER TABLE "charge_and_tax"
   ALTER COLUMN "ledger" SET DATA TYPE VARCHAR(100);

ALTER TABLE "charge_and_tax"
   ADD column if not exists "transaction_response_body" jsonB;

ALTER TABLE "charge_and_tax"
   ADD column if not exists "is_transaction_reversed" boolean;



