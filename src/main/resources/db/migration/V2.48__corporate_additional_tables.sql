ALTER TABLE "corporate_loans"
    ADD COLUMN IF NOT EXISTS custom_start_date timestamp without time zone;

ALTER TABLE "corporate_loans"
    ADD COLUMN IF NOT EXISTS custom_tenor character varying(50);

ALTER TABLE "corporate_loans"
    ADD COLUMN IF NOT EXISTS custom_tenor_duration character varying(50);

-----------

CREATE TABLE IF NOT EXISTS corporate_disburse_loan_details (
                                                               id                        UUID PRIMARY KEY,
                                                               loan_id                   UUID NOT NULL REFERENCES corporate_loans ON DELETE CASCADE,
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

ALTER TABLE corporate_disburse_loan_details
    OWNER TO postgres;

CREATE INDEX IF NOT EXISTS "IX_CorporateDisburseLoanDetails_LoanId"
    ON corporate_disburse_loan_details (loan_id);



-----------------


create table if not exists corporate_loan_actors
(
    id              uuid not null
    primary key,
    user_id         uuid,
    firstname       varchar(255),
    lastname        varchar(255),
    email           varchar(255),
    username        varchar(255),
    phone           varchar(20),
    image           varchar(255),
    is_active       boolean,
    verified        boolean,
    loan_actor_type varchar(50),
    loan_id         uuid
    );

alter table corporate_loan_actors
owner to postgres;


----------------


create table if not exists corporate_loan_repayment_schedule
(
    id                  uuid        not null
    constraint "PK_CorporateLoanRepaymentSchedule"
    primary key,
    loan_id             uuid
    constraint "FK_CorporateLoanRepaymentSchedule_Loan_LoanId"
    references corporate_loans
    on delete cascade,
    deleted_date        timestamp,
    deleted_by_id       uuid,
    delete_by           varchar(100),
    created_by_id       uuid        not null,
    created_by          varchar(50) not null,
    date_created        timestamp   not null,
    last_modified_by_id uuid,
    last_modified_by    varchar(50),
    last_modified_date  timestamp,
    tenant_id           varchar(50) not null,
    due_date            date        not null,
    total_amount        numeric     not null,
    principal           numeric     not null,
    interest            numeric     not null,
    fees                numeric,
    penalty             numeric,
    total_amount_paid   numeric,
    principal_paid      numeric,
    interest_paid       numeric,
    fees_paid           numeric,
    penalty_paid        numeric,
    payment_status      varchar(50) not null,
    grace_period        timestamp,
    interest_accrued    numeric,
    fees_accrued        numeric,
    penalty_accrued     numeric
    );

alter table corporate_loan_repayment_schedule
    owner to postgres;

create index if not exists "IX_CorporateLoanRepaymentSchedule_LoanId"
    on corporate_loan_repayment_schedule (loan_id);



-----

create table if not exists corporate_loan_reconciliation_activity
(
    id                                          uuid                  not null
    constraint "PK_CorporateLoanReconciliationActivity"
    primary key,
    comment                                     text                  not null,
    loan_id                                     uuid                  not null
    constraint "FK_CorporateLoanReconciliationActivity_Loan_LoanId"
    references corporate_loans
    on delete cascade,
    journal_entry_response_for_principal        text,
    journal_entry_response_for_interest         text,
    journal_entry_response_for_penalty          text,
    loan_repayment_json_response                text                  not null,
    is_principal_reconciled                     boolean               not null,
    is_interest_reconciled                      boolean               not null,
    is_penalty_reconciled                       boolean               not null,
    created_by_id                               uuid                  not null,
    created_by                                  text,
    date_created                                timestamp             not null,
    last_modified_by_id                         uuid,
    last_modified_by                            text,
    last_modified_date                          timestamp,
    tenant_id                                   text,
    deleted_sate                                timestamp,
    deleted_by_id                               uuid,
    delete_by                                   text,
    interest_amount_salculated                  numeric,
    interest_amount_credited                    numeric,
    interest_amount_debited                     numeric,
    penalty_amount_calculated                   numeric,
    penalty_amount_credited                     numeric,
    penalty_amount_debited                      numeric,
    principal_amount_calculated                 numeric,
    principal_amount_credited                   numeric,
    principal_amount_debited                    numeric,
    interest_accrual_calculated                 numeric default 0.0   not null,
    interest_accrual_credited                   numeric default 0.0   not null,
    interest_accrual_debited                    numeric default 0.0   not null,
    is_interest_accrual_reconciled              boolean default false not null,
    journal_entry_response_for_interest_accrual text
);

alter table corporate_loan_reconciliation_activity
    owner to postgres;

create index if not exists "IX_CorporateLoanReconciliationActivity_LoanId"
    on corporate_loan_reconciliation_activity (loan_id);


------
create table if not exists corporate_loan_repayment_activity
(
    id                                     uuid                  not null
    constraint "PK_CorporateLoanRepaymentActivity"
    primary key,
    comment                                text                  not null,
    action                                 text                  not null,
    loan_id                                uuid                  not null
    constraint "FK_CorporateLoanRepaymentActivity_Loan_LoanId"
    references corporate_loans
    on delete cascade,
    created_by_id                          uuid,
    created_by                             text,
    date_created                           timestamp,
    last_modified_by_id                    uuid,
    last_modified_by                       text,
    last_modified_date                     timestamp,
    tenant_id                              text,
    deleted_date                           timestamp,
    deleted_by_id                          uuid,
    delete_by                              text,
    emi                                    numeric,
    is_principal_repayment_successful      boolean default false not null,
    interest                               numeric,
    outstanding_principal_at_the_beginning numeric,
    outstanding_principal_at_the_end       numeric,
    principal_component                    numeric,
    is_payment_calculation_completed       boolean default false not null,
    interest_reference_id                  text,
    is_interest_repayment_successful       boolean default false not null,
    is_penalty_repayment_successful        boolean,
    penalty_reference_id                   text,
    principal_reference_id                 text,
    penalty_amount_paid                    numeric
);

alter table corporate_loan_repayment_activity
    owner to postgres;

create index if not exists "IX_CorporateLoanRepaymentActivity_LoanId"
    on corporate_loan_repayment_activity (loan_id);

--------------

create table if not exists corporate_eod_record
(
    id         uuid not null
    constraint "PK_CorporateEODRecord"
    primary key,
    loan_id    uuid not null
    constraint "FK_CorporateEODRecord_Loan"
    references corporate_loans,
    run_date   date not null,
    run_by_id  uuid,
    run_by     varchar(200),
    created_at timestamp with time zone,
                             data_dump  text,
                             status     varchar(50),
    message    varchar(250)
    );

alter table corporate_eod_record
    owner to postgres;

-----

create table if not exists corporate_interest_accrual_activity
(
    id                                       uuid      not null
    constraint "PK_CorporateInterestAccrualActivity"
    primary key,
    loan_id                                  uuid      not null
    constraint "FK_CorporateInterestAccrualActivity_Loan_LoanId"
    references corporate_loans
    on delete cascade,
    interest_accrual                         numeric,
    is_interest_accrual_repayment_successful boolean,
    interest_accrual_reference_id            text,
    action                                   text,
    comment                                  text,
    created_by_id                            uuid      not null,
    created_by                               text,
    date_created                             timestamp not null,
    last_modified_by_id                      uuid,
    last_modified_by                         text,
    last_modified_date                       timestamp,
    tenant_id                                text,
    deleted_date                             timestamp,
    deleted_by_id                            uuid,
    delete_by                                text,
    request                                  text,
    response                                 text
);

alter table corporate_interest_accrual_activity
    owner to postgres;

create index if not exists "IX_CorporateInterestAccrualActivity_LoanId"
    on corporate_interest_accrual_activity (loan_id);


--------------

create table if not exists corporate_loan_activity
(
    id                  uuid         not null
    constraint "PK_CorporateLoanActivity"
    primary key,
    comment_text        text,
    action              varchar(50),
    loan_id             uuid         not null
    constraint "FK_CorporateLoanActivity_Loan_LoanId"
    references corporate_loans
    on delete cascade,
    created_by_id       uuid         not null,
    created_by          varchar(200) not null,
    date_created        timestamp    not null,
    last_modified_by_id uuid,
    last_modified_by    varchar(500) default ''::text,
    last_modified_date  timestamp,
    approved_by         varchar(200) default ''::text,
    approved_by_id      uuid,
    approved_date       timestamp,
    tenant_id           text,
    deleted_date        timestamp,
    deleted_by_id       uuid,
    delete_by           varchar(200) default ''::text,
    next_action         varchar(20)
    );

alter table corporate_loan_activity
    owner to postgres;

create index if not exists "IX_CorporateLoanActivity_LoanId"
    on corporate_loan_activity (loan_id);


----------











