
create table if not exists "lm_in_app_notification"
(
    lm_id uuid    not null constraint "lm_PK_InAppNotification_table" primary key,
    lm_recipient_emails text[],
    lm_event_count integer default 0,
    lm_message text,
    lm_notification_event_type character varying(100) not null,
    lm_roles text[],
    lm_notification_status character varying(50) not null,
    lm_created_by_id uuid,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_modified_by_id uuid,
    lm_modified_by character varying(100),
    lm_date_modified timestamp without time zone
);