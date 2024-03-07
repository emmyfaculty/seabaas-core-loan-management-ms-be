CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
-- Create the "disbursement_method" table
CREATE TABLE IF NOT EXISTS "disbursement_method" (
    "id" UUID DEFAULT uuid_generate_v4() NOT NULL,
    "disbursement_name" VARCHAR(50) NOT NULL,
    "is_disbursement_date_required" INTEGER default 0,
    "created_by" VARCHAR(200) NOT NULL,
    "date_created" TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    "last_modified_by_id" UUID,
    "last_modified_by" VARCHAR(200),
    "last_modified_date" TIMESTAMP WITHOUT TIME ZONE,

    CONSTRAINT "PK_DisbursementMethod" PRIMARY KEY ("id"),
    CONSTRAINT "UNQ_DisbursementMethod_DisbursementName" UNIQUE ("disbursement_name")
    );

-- Set the owner of the table to "loanmanagementdb"
--ALTER TABLE "disbursement_method" OWNER TO loanmanagementdb;

CREATE INDEX "IX_DisbursementMethod_DisbursementName" ON "disbursement_method" USING btree ("disbursement_name");
-- Grant permissions to "loanmanagementdb"
--GRANT SELECT, REFERENCES, TRIGGER ON TABLE "disbursement_method" TO loanmanagementdb;
