-- tables creation
CREATE TABLE IF NOT EXISTS "system_events_audit" (
    "id" uuid NOT NULL,
    "event_type" character varying(50) NOT NULL,
    "event_description" json,
    "actor_id" uuid NOT NULL,
    "loan_id" uuid NOT NULL,
    "actor_username" character varying(200),
    "details" json,
    "access_ip_address" character varying(45),
    "access_location" character varying(200),
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone
    );
--ALTER TABLE "system_events_audit" OWNER TO loanmanagementdb;

ALTER TABLE ONLY "system_events_audit"
    ADD CONSTRAINT "PK_SystemEventsAudit" PRIMARY KEY ("id");

CREATE INDEX "IX_SystemEventsAudit_Id" ON "system_events_audit" USING btree ("id");

ALTER TABLE ONLY "system_events_audit"
    ADD CONSTRAINT "FK_SystemEventsAudit_Loan_loanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

--GRANT SELECT,REFERENCES,TRIGGER ON TABLE "system_events_audit" TO loanmanagementdb;

