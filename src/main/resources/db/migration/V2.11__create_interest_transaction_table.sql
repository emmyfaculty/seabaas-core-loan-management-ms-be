-- tables creation
CREATE TABLE IF NOT EXISTS "interest_transaction" (
    "id" uuid NOT NULL,
    "loan_id" uuid NOT NULL,
    "loan_repayment_schedule_id" uuid NOT NULL,
    "tranaction_type" VARCHAR(200) NOT NULL,
    "value" VARCHAR(200),
    "created_by" VARCHAR(200),
    "creared_at" timestamp without time zone NOT NULL
    );

ALTER TABLE ONLY "interest_transaction"
    ADD CONSTRAINT "PK_Interest_transaction" PRIMARY KEY ("id");

ALTER TABLE ONLY "interest_transaction"
    ADD CONSTRAINT "FK_Interest_trasaction_Loan" FOREIGN KEY ("loan_id") REFERENCES "loan"("id");

ALTER TABLE ONLY "interest_transaction"
    ADD CONSTRAINT "FK_Interest_trasaction_Loan_schedule" FOREIGN KEY ("loan_repayment_schedule_id") REFERENCES "loan_repayment_schedule"("id");
