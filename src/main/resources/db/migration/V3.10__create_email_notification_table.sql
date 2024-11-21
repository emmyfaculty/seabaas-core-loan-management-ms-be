
create table if not exists "lm_email_notification"
(
    lm_id uuid    not null constraint "lm_PK_EmailNotification_table" primary key,
    lm_loan_id uuid,
    lm_request_id uuid,
    lm_current_loan_status character varying(100) not null,
    lm_notification_event_type character varying(100) not null,
    lm_recipient_email character varying(100) not null,
    lm_notification_status character varying(50) not null,
    lm_json_request_data JSONB not null,
    lm_created_by_id uuid,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_last_sent_date timestamp without time zone,
    lm_next_sent_date timestamp without time zone,
    lm_retry_count integer DEFAULT 0,
    lm_errors text
);


ALTER TABLE ONLY "lm_email_notification"
    ADD CONSTRAINT "lm_FK_Loan_LoanId" FOREIGN KEY ("lm_loan_id") REFERENCES "lm_loan"("lm_id") ON DELETE CASCADE;

ALTER TABLE ONLY "lm_email_notification"
    ADD CONSTRAINT "lm_FK_loan_mgm_request_id" FOREIGN KEY("lm_request_id") REFERENCES "lm_loan_management_request" ("lm_id")
    ON DELETE CASCADE;
