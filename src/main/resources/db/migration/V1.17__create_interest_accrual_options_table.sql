CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
-- Create the "interest_accrual_options" table
CREATE TABLE IF NOT EXISTS "interest_accrual_options" (
    "id" UUID DEFAULT uuid_generate_v4() NOT NULL,
    "accrual_option" VARCHAR(500) NOT NULL,
    "accrual_behaviour" integer DEFAULT 0, -- 0 - wait till scheduled date: 1 - accrual upon approval
    "created_by" VARCHAR(200) NOT NULL,
    "date_created" TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    "last_modified_by_id" UUID,
    "last_modified_by" VARCHAR(200),
    "last_modified_date" TIMESTAMP WITHOUT TIME ZONE,

    CONSTRAINT "PK_InterestAccrualOptions" PRIMARY KEY ("id"),
    CONSTRAINT "UNQ_InterestAccrualOptions_accrual_option" UNIQUE ("accrual_option")
    );

CREATE INDEX "IX_InterestAccrualOptions_AccrualOption" ON "interest_accrual_options" USING btree ("accrual_option");

-- Insert accrual_option into the "interest_accrual_options" table
INSERT INTO "interest_accrual_options" ("accrual_option", "created_by", "date_created", "accrual_behaviour")
VALUES
    ('On Request Approval', 'admin', CURRENT_TIMESTAMP, 1),
    ('Scheduled Date', 'admin', CURRENT_TIMESTAMP, 0);

