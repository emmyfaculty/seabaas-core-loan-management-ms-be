

create table if not exists "lm_charge"
(
    lm_charge_id uuid not null constraint "lm_PK_Charge_table" primary key,
    lm_name character varying(255) not null,
    lm_description character varying(255),
    lm_currency character varying(10) not null,
    lm_accounting_event character varying(40) not null,
    lm_currency_id uuid not null,
    lm_created_by_id uuid not null,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_last_modified_by_id uuid,
    lm_last_modified_by character varying(100),
    lm_last_modified_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_request_id uuid not null,
    lm_loan_id uuid
);

ALTER TABLE ONLY "lm_charge"
    ADD CONSTRAINT "lm_FK_Loan_LoanRequestId" FOREIGN KEY ("lm_request_id") REFERENCES "lm_loan_management_request"("lm_id");


ALTER TABLE ONLY "lm_charge"
    ADD CONSTRAINT "lm_FK_Loan_LoanId" FOREIGN KEY ("lm_loan_id") REFERENCES "lm_loan"("lm_id") ON DELETE CASCADE;
--------------------------------------------------------------
create table if not exists "lm_charge_applicable_tax"
(
    lm_id uuid not null constraint "lm_PK_Charge_applicable_tax_table" primary key,
    lm_tax_id uuid not null,
    lm_charge_id uuid not null,
    lm_tax_name character varying(255) not null,
    lm_created_by_id uuid not null,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_last_modified_by_id uuid,
    lm_last_modified_by character varying(100),
    lm_last_modified_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE ONLY "lm_charge_applicable_tax"
    ADD CONSTRAINT "lm_FK_LMCharge_chargeId" FOREIGN KEY ("lm_charge_id") REFERENCES "lm_charge"("lm_charge_id") ON DELETE CASCADE;
--------------------------------------------------------------
create table if not exists "lm_charge_impacted_ledger"
(
    lm_id uuid not null constraint "lm_PK_lm_charge_impacted_ledger_table" primary key,
    lm_ledger_id uuid not null,
    lm_charge_id uuid not null,
    lm_ledger_name character varying(255) not null,
    lm_ledger_code character varying(255) not null,
    lm_balance_impact character varying(20) not null,
    lm_allocation numeric null,
    lm_gl_class character varying(100) not null,
    lm_created_by_id uuid not null,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_last_modified_by_id uuid,
    lm_last_modified_by character varying(100),
    lm_last_modified_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE ONLY "lm_charge_impacted_ledger"
    ADD CONSTRAINT "lm_FK_LMCharge_chargeId" FOREIGN KEY ("lm_charge_id") REFERENCES "lm_charge"("lm_charge_id") ON DELETE CASCADE;

--------------------------------------------------------------
create table if not exists "lm_charge_value"
(
    lm_charge_value_id uuid not null constraint "lm_PK_charge_value_table" primary key,
    lm_charge_type character varying(100) not null,
    lm_charge_type_array JSONB not null,
    lm_charge_id uuid not null,
    lm_created_by_id uuid not null,
    lm_created_by character varying(100) not null,
    lm_date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    lm_last_modified_by_id uuid,
    lm_last_modified_by character varying(100),
    lm_last_modified_date timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE ONLY "lm_charge_value"
    ADD CONSTRAINT "lm_FK_LMCharge_chargeId" FOREIGN KEY ("lm_charge_id") REFERENCES "lm_charge"("lm_charge_id") ON DELETE CASCADE;
