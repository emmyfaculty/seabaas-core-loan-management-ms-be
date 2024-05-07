CREATE TABLE IF NOT EXISTS corporate_loans (
    id uuid PRIMARY KEY,
    product_id uuid,
    customer_name varchar(100) NOT NULL,
    customer_id varchar(100) NOT NULL,
    acct_no varchar(20) NOT NULL,
    bvn varchar(20) NOT NULL,
    product_purpose varchar(100),
    principal numeric(18, 4),
    interest_rate integer,
    tenor_value integer,
    tenor_period varchar(20),
    is_moratorium_req boolean,
    moratorium_value integer,
    moratorium_period varchar(50),
    moratorium_duration varchar(50),
    is_grace_req boolean,
    grace_value integer,
    grace_period varchar(20),
    disburse_methd varchar(50),
    disburse_acct varchar(50),
    disburse_date timestamp,
    other_acct_no varchar(50),
    is_disburse_not_req boolean,
    notification_channel varchar(200),
    repayment_channel varchar(200),
    repayment_source varchar(200),
    repayment_acct varchar(200),
    status varchar(20),
    tenant_id text,
    created_by varchar(200) NOT NULL,
    created_by_id uuid NOT NULL,
    date_created timestamp NOT NULL,
    last_modified_by_id uuid,
    last_modified_by varchar(200),
    last_modified_date timestamp,
    reviewed_by varchar(200),
    reviewed_by_id uuid,
    reviewed_date timestamp,
    deleted_date timestamp,
    deleted_by_id uuid,
    delete_by varchar(200),
    request_status text,
    repayment_frequency varchar(200),
    repayment_frequency_period varchar(200),
    repayment_frequency_start_date text,
    repayment_frequency_value text,
    repayment_pattern varchar(200),
    disbursement_account_ledger_id varchar(50) DEFAULT ''::character varying,
    customer_category varchar(100) DEFAULT 'Corporate'::character varying NOT NULL,
    loan_account varchar(50),
    old_data text,
    is_notification_enabled boolean DEFAULT false NOT NULL,
    supporting_document text,
    currency varchar(3),
    channel varchar(30),
    draft_level integer,
    application_stage varchar(30),
    disbursement_account_source varchar(500),
    interest_accrual_option varchar(200),
    running_balance numeric(18, 4) DEFAULT 0.0,
    execution_date timestamp,
    is_processed boolean DEFAULT false,
    product_type uuid,
    initiator_branch varchar(500),
    reviewer_branch varchar(500),
    reviewer varchar(500),
    is_draft boolean DEFAULT false,
    reviewer_comment text,
    product_name varchar(500),
    is_request boolean DEFAULT true,
    is_record boolean DEFAULT false,
    relationship_officer varchar(200),
    is_super_user boolean DEFAULT false,
    is_staff boolean DEFAULT false,
    relationship_officer_name varchar(500),
    picked varchar(20) DEFAULT 'N'::character varying,
    disbursed varchar(20) DEFAULT 'N'::character varying,
    picked_date_time varchar(50),
    retry_count numeric DEFAULT 0,
    next_retry_time numeric DEFAULT 0,
    is_equity_req boolean DEFAULT false NOT NULL,
    equity_contribution numeric(18, 2) DEFAULT 0,
    turnover_earn_period char(10),
    turnover_earning_type char(10),
    turnover_duration integer,
    earn_value numeric(18, 4)
    );

ALTER TABLE corporate_loans OWNER TO postgres;

CREATE UNIQUE INDEX IF NOT EXISTS IX_Corporate_Loan_LoanAccount ON corporate_loans (loan_account);

CREATE INDEX IF NOT EXISTS IX_Corporate_Loan_ProductId ON corporate_loans (product_id);

---
CREATE TABLE IF NOT EXISTS corporate_loans_disburse_details (
                                                                id                        UUID NOT NULL CONSTRAINT PK_CorporateLoanDisburseDetails PRIMARY KEY,
                                                                loan_id                   UUID NOT NULL CONSTRAINT FK_CorporateLoanDisburseLoanDetails_LoanId REFERENCES corporate_loans(id) ON DELETE CASCADE,
    disbursement_method       VARCHAR(50) NOT NULL,
    disburse_date             TIMESTAMP,
    created_by_id             UUID NOT NULL,
    created_by                VARCHAR(50) NOT NULL,
    date_created              TIMESTAMP NOT NULL,
    last_modified_by_id       UUID,
    last_modified_by          VARCHAR(50),
    last_modified_date        TIMESTAMP,
    approved_by               TEXT,
    approved_by_id            UUID,
    approved_date             TIMESTAMP,
    tenant_id                 VARCHAR(50) NOT NULL,
    deleted_date              TIMESTAMP,
    deleted_by_id             UUID,
    delete_by                 VARCHAR(100),
    journal_request_body      JSONB,
    journal_response_body     JSONB,
    is_disbursement_success   BOOLEAN DEFAULT FALSE,
    transaction_reversal_body JSONB,
    is_transaction_reversed   BOOLEAN
    );

ALTER TABLE corporate_loans_disburse_details OWNER TO postgres;

CREATE INDEX IF NOT EXISTS IX_CorporateLoansDisburseDetails_LoanId
    ON corporate_loans_disburse_details (loan_id);

CREATE TABLE IF NOT EXISTS public.corporate_charge_and_tax (
                                                               id                             UUID NOT NULL CONSTRAINT PK_CorporateChargeAndTax PRIMARY KEY,
                                                               charge_type                    VARCHAR(50),
    charge                         INTEGER NOT NULL,
    unit                           VARCHAR(20),
    apply                          VARCHAR(200),
    initiate_charge_deduction      BOOLEAN NOT NULL,
    charge_amount_type             TEXT,
    initiate_charge_after          INTEGER NOT NULL,
    percent_charge                 TEXT,
    deduction_pattern              TEXT,
    period                         VARCHAR(50),
    period_num                     INTEGER NOT NULL,
    posting_frequency              TEXT,
    name                           VARCHAR(200),
    description                    VARCHAR(200),
    code                           VARCHAR(20),
    type                           VARCHAR(20),
    ledger                         VARCHAR(100),
    created_by_id                  UUID NOT NULL,
    created_by                     VARCHAR(200) NOT NULL,
    date_created                   TIMESTAMP NOT NULL,
    last_modified_by_id            UUID,
    last_modified_by               VARCHAR(200),
    last_modified_date             TIMESTAMP,
    approved_by                    VARCHAR(200),
    approved_by_id                 UUID,
    approved_date                  TIMESTAMP,
    tenant_id                      TEXT,
    deleted_date                   TIMESTAMP,
    deleted_by_id                  UUID,
    delete_by                      VARCHAR(200),
    charge_tax_request_json        JSONB,
    charge_tax_response_json       JSONB,
    is_journal_posted              BOOLEAN,
    loan_id                        UUID,
    transaction_response_body      JSONB,
    is_transaction_reversed        BOOLEAN
    );

ALTER TABLE public.corporate_charge_and_tax OWNER TO postgres;


CREATE TABLE IF NOT EXISTS corporate_equity_contribution (
                                                             id                         UUID NOT NULL,
                                                             journal_request_body       JSONB,
                                                             journal_response_body      JSONB,
                                                             transaction_reversal_body  JSONB,
                                                             created_by_id              UUID NOT NULL,
                                                             created_by                 VARCHAR(50) NOT NULL,
    date_created               TIMESTAMP NOT NULL,
    last_modified_by_id        UUID,
    last_modified_by           VARCHAR(50),
    last_modified_date         TIMESTAMP,
    deleted_date               TIMESTAMP,
    is_transaction_reversed    BOOLEAN DEFAULT FALSE NOT NULL,
    is_transaction_success     BOOLEAN DEFAULT FALSE NOT NULL,
    delete_by                  VARCHAR(100),
    loan_id                    UUID NOT NULL,
    deleted_by_id              UUID,
    CONSTRAINT PK_CorporateEquityContribution PRIMARY KEY (id)
    );

ALTER TABLE corporate_equity_contribution OWNER TO postgres;

CREATE TABLE IF NOT EXISTS corporate_loans_activity (
                                                        id                  UUID NOT NULL,
                                                        comment_text        TEXT,
                                                        action              VARCHAR(50),
    loan_id             UUID NOT NULL,
    created_by_id       UUID NOT NULL,
    created_by          VARCHAR(200) NOT NULL,
    date_created        TIMESTAMP NOT NULL,
    last_modified_by_id UUID,
    last_modified_by    VARCHAR(500) DEFAULT ''::TEXT,
    last_modified_date  TIMESTAMP,
    approved_by         VARCHAR(200) DEFAULT ''::TEXT,
    approved_by_id      UUID,
    approved_date       TIMESTAMP,
    tenant_id           TEXT,
    deleted_date        TIMESTAMP,
    deleted_by_id       UUID,
    delete_by           VARCHAR(200) DEFAULT ''::TEXT,
    next_action         VARCHAR(20),
    CONSTRAINT PK_LoanActivity PRIMARY KEY (id),
    CONSTRAINT FK_LoanActivity_Loan_LoanId FOREIGN KEY (loan_id) REFERENCES public.loan(id) ON DELETE CASCADE
    );

CREATE INDEX IF NOT EXISTS IX_CorporateLoanActivity_LoanId ON corporate_loans_activity (loan_id);

ALTER TABLE corporate_loans_activity OWNER TO postgres;


CREATE TABLE IF NOT EXISTS corporate_loans_actors (
                                                      id              UUID PRIMARY KEY NOT NULL,
                                                      user_id         UUID,
                                                      firstname       VARCHAR(255),
    lastname        VARCHAR(255),
    email           VARCHAR(255),
    username        VARCHAR(255),
    phone           VARCHAR(20),
    image           VARCHAR(255),
    is_active       BOOLEAN,
    verified        BOOLEAN,
    loan_actor_type VARCHAR(50),
    loan_id         UUID
    );

ALTER TABLE corporate_loans_actors OWNER TO postgres;
CREATE INDEX IF NOT EXISTS "IX_CorporateLoansActors_Id" ON corporate_loans_actors (id);
CREATE INDEX IF NOT EXISTS "IX_CorporateLoansActors_UserId" ON corporate_loans_actors (user_id);

create table if not exists corporate_loans_asset
(
    id               uuid           not null
    constraint "PK_CorporateLoanAsset"
    primary key,
    loan_id          uuid,
    asset_id         uuid           not null,
    asset_name       varchar(50)    not null,
    asset_value      numeric(18, 4) not null,
    address          varchar(100),
    file_name        varchar(255),
    file_url         varchar(150)   not null,
    document_content text,
    collateral_id    uuid,
    collateral_type  varchar(100)
    );

alter table corporate_loans_asset
    owner to postgres;

create index if not exists "IX_CorporateLoanAsset_LoanId"
    on corporate_loans_asset (loan_id);
create index if not exists "IX_CorporateLoanAsset_CollateralId"
    on corporate_loans_asset (collateral_id);

CREATE TABLE IF NOT EXISTS corporate_system_events_audit (
    id                  UUID PRIMARY KEY NOT NULL,
    event_type          VARCHAR(50) NOT NULL,
    actor_id            UUID NOT NULL,
    loan_id             UUID,
    actor_username      VARCHAR(200),
    access_ip_address   VARCHAR(45),
    access_location     VARCHAR(200),
    created_by          VARCHAR(200) NOT NULL,
    date_created        TIMESTAMP NOT NULL,
    last_modified_by_id UUID,
    last_modified_by    VARCHAR(200),
    last_modified_date  TIMESTAMP,
    details             TEXT,
    event_description   VARCHAR(500),
    user_agent          TEXT
    );

ALTER TABLE corporate_system_events_audit
    OWNER TO postgres;

CREATE INDEX IF NOT EXISTS "IX_CorporateSystemEventsAudit_Id" ON corporate_system_events_audit (id);


