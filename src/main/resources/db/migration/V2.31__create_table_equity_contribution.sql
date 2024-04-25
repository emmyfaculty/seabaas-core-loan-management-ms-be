
CREATE TABLE IF NOT EXISTS "equity_contribution" (
    "id" uuid NOT NULL,
    "journal_request_body" jsonB,
    "journal_response_body" jsonB,
    "transaction_reversal_body" jsonB,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(50) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(50),
    "last_modified_date" timestamp without time zone,
    "deleted_date" timestamp without time zone,
    "is_transaction_reversed" boolean default false not null,
    "is_transaction_success" boolean default false not null,
    "delete_by" character varying(100),
    "loan_id" uuid not null
);