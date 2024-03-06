CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
-- Create the "installment_frequency" table
CREATE TABLE IF NOT EXISTS "installment_frequency" (
    "id" UUID DEFAULT uuid_generate_v4() NOT NULL,
    "frequency_name" VARCHAR(20) NOT NULL,
    "created_by" VARCHAR(200) NOT NULL,
    "date_created" TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    "last_modified_by_id" UUID,
    "last_modified_by" VARCHAR(200),
    "last_modified_date" TIMESTAMP WITHOUT TIME ZONE,

    CONSTRAINT "PK_InstallmentFrequency" PRIMARY KEY ("id"),
    CONSTRAINT "UNQ_InstallmentFrequency_FrequencyName" UNIQUE ("frequency_name")
    );

-- Set the owner of the table to "loanmanagementdb"
--ALTER TABLE "installment_frequency" OWNER TO loanmanagementdb;

CREATE INDEX "IX_InstallmentFrequency_FrequencyName" ON "installment_frequency" USING btree ("frequency_name");
-- Grant permissions to "loanmanagementdb"
--GRANT SELECT, REFERENCES, TRIGGER ON TABLE "installment_frequency" TO loanmanagementdb;
