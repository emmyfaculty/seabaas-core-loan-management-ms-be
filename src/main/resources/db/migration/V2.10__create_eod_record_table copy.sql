-- tables creation
CREATE TABLE IF NOT EXISTS "eod_record" (
    "id" uuid NOT NULL,
    "loan_id" uuid NOT NULL,
    "run_date" date NOT NULL,
    "run_by_id" uuid,
    "run_by" character varying(200),
    "creared_at" timestamp without time zone NOT NULL
    );

ALTER TABLE ONLY "eod_record"
    ADD CONSTRAINT "PK_EODRecord" PRIMARY KEY ("id");

ALTER TABLE ONLY "eod_record"
    ADD CONSTRAINT "FK_EODRecord_Loan" FOREIGN KEY ("loan_id") REFERENCES "loan"("id");
