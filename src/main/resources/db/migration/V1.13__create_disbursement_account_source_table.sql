CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
-- Create the "disbursement_account_source" table
CREATE TABLE IF NOT EXISTS "disbursement_account_source" (
    "id" UUID DEFAULT uuid_generate_v4() NOT NULL,
    "account_source" VARCHAR(50) NOT NULL,
    "created_by" VARCHAR(200) NOT NULL,
    "date_created" TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    "last_modified_by_id" UUID,
    "last_modified_by" VARCHAR(200),
    "last_modified_date" TIMESTAMP WITHOUT TIME ZONE,

    CONSTRAINT "PK_DisbursementAccountSource" PRIMARY KEY ("id"),
    CONSTRAINT "UNQ_DisbursementMethod_AccountSource" UNIQUE ("account_source")
    );

CREATE INDEX "IX_DisbursementAccountSource_AccountSource" ON "disbursement_account_source" USING btree ("account_source");
