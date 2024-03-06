-- create seabaas loanmgmtdb
--CREATE SCHEMA IF NOT EXISTS loanmgmtdb;
--ALTER SCHEMA loanmgmtdb OWNER TO postgres;

-- COMMENT ON SCHEMA seabaas IS 'standard seabaas schema';

SET default_tablespace = '';
SET default_table_access_method = heap;


DO $$ 
BEGIN
IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE  rolname = 'loanmanagementdb') THEN

    create role loanmanagementdb;

    CREATE USER loanmanagementdb
         superuser
         createdb
         createrole;
END IF;
END $$;

GRANT loanmanagementdb TO loanmgmt;


-- tables creation
CREATE TABLE IF NOT EXISTS "accounting_entry" (
                                                  "id" uuid NOT NULL,
                                                  "account_event" character varying(50) NOT NULL,
    "debit_ledger" json,
    "credit_ledger" json,
    "product_id" uuid NOT NULL,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200),
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text
    );
ALTER TABLE "accounting_entry" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "charge_and_tax" (
"id" uuid NOT NULL,
"charge_type" character varying(50),
    "charge" integer NOT NULL,
    "unit" character varying(20),
    "apply" character varying(200),
    "initiate_charge_deduction" boolean NOT NULL,
    "charge_amount_type" text,
    "initiate_charge_after" integer NOT NULL,
    "percent_charge" text,
    "deduction_pattern" text,
    "period" character varying(50),
    "period_num" integer NOT NULL,
    "posting_frequency" text,
    "name" character varying(200),
    "description" character varying(200),
    "code" character varying(20),
    "type" character varying(20),
    "ledger" json,
    "charge_tax_json" json,
    "charge_tax_penalty_id" uuid NOT NULL,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200)
    );
ALTER TABLE "charge_and_tax" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "charges_taxes_penalty" (
"id" uuid NOT NULL,
"charge_tax_event" json,
"is_penalty_req" boolean NOT NULL,
"breach_penalty" character varying(200),
    "interest_rate" integer,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" text,
    "product_id" uuid NOT NULL
    );
ALTER TABLE "charges_taxes_penalty" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "disburse_loan_details" (
"id" uuid NOT NULL,
"loan_id" uuid NOT NULL,
"journal_posting_request" json,
"disbursement_method" character varying(50) NOT NULL,
    "jourrnal_posting_response" json,
    "disburse_date" timestamp without time zone,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(50) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(50),
    "last_modified_date" timestamp without time zone,
    "approved_by" text,
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" character varying(50) NOT NULL,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(100)
    );
ALTER TABLE "disburse_loan_details" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "eligibility_criteria_security_doc" (
                                                                   "id" uuid NOT NULL,
                                                                   "security_doc_id" uuid,
                                                                   "product_eligibility_criteria_id" uuid NOT NULL,
                                                                   "other_eligibility_req_id" uuid,
                                                                   "value" numeric(18,4),
    "unit" character varying(50),
    "security_doc_name" character varying(200),
    "other_eligibility_req_json" json,
    "product_id" uuid,
    "type" text
    );
ALTER TABLE "eligibility_criteria_security_doc" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "interest_accrual_activity" (
"id" uuid NOT NULL,
"loan_id" uuid NOT NULL,
"interest_accrual" numeric,
"is_interest_accrual_repayment_successful" boolean,
"interest_accrual_reference_id" text,
"action" text,
"comment" text,
"created_by_id" uuid NOT NULL,
"created_by" text,
"date_created" timestamp without time zone NOT NULL,
"last_modified_by_id" uuid,
"last_modified_by" text,
"last_modified_date" timestamp without time zone,
"tenant_id" text,
"deleted_date" timestamp without time zone,
"deleted_by_id" uuid,
"delete_by" text,
"request" text,
"response" text
);
ALTER TABLE "interest_accrual_activity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan" (
    "id" uuid NOT NULL,
    "product_id" uuid,
    "customer_name" character varying(100) NOT NULL,
    "customer_id" character varying(100) NOT NULL,
    "acct_no" character varying(20) NOT NULL,
    "bvn" character varying(20) NOT NULL,
    "product_purpose" character varying(100),
    "principal" numeric(18,4),
    "interest_rate" integer,
    "tenor_value" integer,
    "tenor_period" character varying(20),
    "is_moratorium_req" boolean,
    "moratorium_value" integer,
    "moratorium_period" character varying(50),
    "moratorium_duration" character varying(50),
    "is_grace_req" boolean,
    "grace_value" integer,
    "grace_period" character varying(20),
    "disburse_methd" character varying(50),
    "disburse_acct" character varying(50),
    "disburse_date" timestamp without time zone,
    "other_acct_no" character varying(50),
    "is_disburse_not_req" boolean,
    "notification_channel" character varying(200),
    "repayment_channel" character varying(200),
    "repayment_source" character varying(200),
    "repayment_acct" character varying(200),
    "status" character varying(20),
    "tenant_id" text,
    "created_by" character varying(200) NOT NULL,
    "created_by_id" uuid NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200),
    "request_status" text,
    "equity_contribution" numeric,
    "repayment_frequency" character varying(200),
    "repayment_frequency_period" character varying(200),
    "repayment_frequency_start_date" text,
    "repayment_frequency_value" text,
    "repayment_pattern" character varying(200),
    "disbursement_account_ledger_id" character varying(50) DEFAULT ''::character varying,
    "customer_category" character varying(100) DEFAULT 'Individual'::character varying NOT NULL,
    "loan_account" character varying(50) DEFAULT ''::character varying NOT NULL,
    "old_data" text,
    "is_notification_enabled" boolean DEFAULT false NOT NULL,
    "supporting_document" text
    );
ALTER TABLE "loan" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_activity" (
                                               "id" uuid NOT NULL,
                                               "comment_text" text,
                                               "action" character varying(50),
    "loan_id" uuid NOT NULL,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200) DEFAULT ''::text,
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200) DEFAULT ''::text,
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200) DEFAULT ''::text
    );
ALTER TABLE "loan_activity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_asset" (
                                            "id" uuid NOT NULL,
                                            "loan_id" uuid NOT NULL,
                                            "asset_id" uuid NOT NULL,
                                            "asset_name" character varying(50) NOT NULL,
    "asset_value" numeric(18,4) NOT NULL,
    "address" character varying(100),
    "file_name" character varying(255),
    "file_url" character varying(150) NOT NULL
    );
ALTER TABLE "loan_asset" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_defaulters" (
"id" uuid NOT NULL,
"loan_id" uuid NOT NULL,
"no_of_day_defaulted" integer NOT NULL,
"created_dy_id" uuid NOT NULL,
"created_by" text,
"date_created" timestamp without time zone NOT NULL,
"last_modified_by_id" uuid,
"last_modified_by" text,
"last_modified_date" timestamp without time zone,
"approved_by" text,
"approved_by_id" uuid,
"approved_date" timestamp without time zone,
"penalty_charges" numeric,
"tenant_id" text,
"defaulted_interest_amount" numeric DEFAULT 0.0 NOT NULL,
"defaulted_principal_amount" numeric DEFAULT 0.0 NOT NULL
);
ALTER TABLE "loan_defaulters" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_reconciliation_activity" (
                                                              "id" uuid NOT NULL,
                                                              "comment" text NOT NULL,
                                                              "loan_id" uuid NOT NULL,
                                                              "journal_entry_response_for_principal" text,
                                                              "journal_entry_response_for_interest" text,
                                                              "journal_entry_response_for_penalty" text,
                                                              "loan_repayment_json_response" text NOT NULL,
                                                              "is_principal_reconciled" boolean NOT NULL,
                                                              "is_interest_reconciled" boolean NOT NULL,
                                                              "is_penalty_reconciled" boolean NOT NULL,
                                                              "created_by_id" uuid NOT NULL,
                                                              "created_by" text,
                                                              "date_created" timestamp without time zone NOT NULL,
                                                              "last_modified_by_id" uuid,
                                                              "last_modified_by" text,
                                                              "last_modified_date" timestamp without time zone,
                                                              "tenant_id" text,
                                                              "deleted_sate" timestamp without time zone,
                                                              "deleted_by_id" uuid,
                                                              "delete_by" text,
                                                              "interest_amount_salculated" numeric,
                                                              "interest_amount_credited" numeric,
                                                              "interest_amount_debited" numeric,
                                                              "penalty_amount_calculated" numeric,
                                                              "penalty_amount_credited" numeric,
                                                              "penalty_amount_debited" numeric,
                                                              "principal_amount_calculated" numeric,
                                                              "principal_amount_credited" numeric,
                                                              "principal_amount_debited" numeric,
                                                              "interest_accrual_calculated" numeric DEFAULT 0.0 NOT NULL,
                                                              "interest_accrual_credited" numeric DEFAULT 0.0 NOT NULL,
                                                              "interest_accrual_debited" numeric DEFAULT 0.0 NOT NULL,
                                                              "is_interest_accrual_reconciled" boolean DEFAULT false NOT NULL,
                                                              "journal_entry_response_for_interest_accrual" text
);
ALTER TABLE "loan_reconciliation_activity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_repayment_activity" (
                                                         "id" uuid NOT NULL,
                                                         "comment" text NOT NULL,
                                                         "action" text NOT NULL,
                                                         "loan_id" uuid NOT NULL,
                                                         "created_by_id" uuid,
                                                         "created_by" text,
                                                         "date_created" timestamp without time zone,
                                                         "last_modified_by_id" uuid,
                                                         "last_modified_by" text,
                                                         "last_modified_date" timestamp without time zone,
                                                         "tenant_id" text,
                                                         "deleted_date" timestamp without time zone,
                                                         "deleted_by_id" uuid,
                                                         "delete_by" text,
                                                         "emi" numeric,
                                                         "is_principal_repayment_successful" boolean DEFAULT false NOT NULL,
                                                         "interest" numeric,
                                                         "outstanding_principal_at_the_beginning" numeric,
                                                         "outstanding_principal_at_the_end" numeric,
                                                         "principal_component" numeric,
                                                         "is_payment_calculation_completed" boolean DEFAULT false NOT NULL,
                                                         "interest_reference_id" text,
                                                         "is_interest_repayment_successful" boolean DEFAULT false NOT NULL,
                                                         "is_penalty_repayment_successful" boolean,
                                                         "penalty_reference_id" text,
                                                         "principal_reference_id" text,
                                                         "penalty_amount_paid" numeric
);
ALTER TABLE "loan_repayment_activity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "loan_repayment_schedule" (
                                                         "id" uuid NOT NULL,
                                                         "loan_id" uuid,
                                                         "schedule_data" json NOT NULL,
                                                         "deleted_date" timestamp without time zone,
                                                         "deleted_by_id" uuid,
                                                         "delete_by" character varying(100),
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(50) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(50),
    "last_modified_date" timestamp without time zone,
    "tenant_id" character varying(50) NOT NULL
    );
ALTER TABLE "loan_repayment_schedule" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "look_up_info" (
                                              "id" uuid NOT NULL,
                                              "name" character varying(50) NOT NULL,
    "type" character varying(255)
    );
ALTER TABLE "look_up_info" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "other_eligibility_req" (
"id" uuid NOT NULL,
"title" character varying(200) NOT NULL,
    "status" character varying(50),
    "description" character varying(250),
    "accepted_format" text,
    "is_doc_required" boolean DEFAULT false NOT NULL,
    "period_value" integer NOT NULL,
    "period" character varying(50),
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200)
    );
ALTER TABLE "other_eligibility_req" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "pricing_configuration" (
"id" uuid NOT NULL,
"int_calc_method" character varying(50) NOT NULL,
    "int_compute_days" character varying(100),
    "int_rate_config_band" json,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200),
    "product_id" uuid NOT NULL
    );
ALTER TABLE "pricing_configuration" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "product" (
"id" uuid NOT NULL,
"name" character varying(50) NOT NULL,
    "description" character varying(255),
    "code" character varying(15),
    "type" character varying(50),
    "type_id" uuid,
    "category" character varying(100),
    "category_id" uuid,
    "sub_category" character varying(100),
    "sub_category_id" uuid,
    "currency" character varying(10) NOT NULL,
    "currency_id" uuid NOT NULL,
    "max_loan_tenure" integer NOT NULL,
    "max_loan_tenure_period" character varying(50) NOT NULL,
    "min_loan_tenure" integer NOT NULL,
    "min_loan_tenure_period" character varying(50) NOT NULL,
    "min_loan_principal" numeric(18,4) DEFAULT 0.0 NOT NULL,
    "max_loan_principal" numeric(18,4) DEFAULT 0.0 NOT NULL,
    "min_interest_rate" integer DEFAULT 0 NOT NULL,
    "max_interest_rate" integer DEFAULT 0 NOT NULL,
    "allow_multiple_req" boolean DEFAULT false NOT NULL,
    "is_draft" boolean DEFAULT false NOT NULL,
    "status" character varying(50),
    "request_status" text,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200),
    "current_step" integer NOT NULL,
    "customer_category" character varying(50),
    "is_notification_enabled" boolean DEFAULT false NOT NULL,
    "old_data" text,
    "supporting_document" text
    );
ALTER TABLE "product" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "product_activity" (
                                                  "id" uuid NOT NULL,
                                                  "comment" text,
                                                  "action" text,
                                                  "created_by_id" uuid NOT NULL,
                                                  "created_by" text,
                                                  "date_created" timestamp without time zone NOT NULL,
                                                  "last_modified_by_id" uuid,
                                                  "last_modified_by" text,
                                                  "last_modified_date" timestamp without time zone,
                                                  "approved_by" text,
                                                  "approved_by_id" uuid,
                                                  "approved_date" timestamp without time zone,
                                                  "tenant_id" text,
                                                  "deleted_date" timestamp without time zone,
                                                  "deleted_by_id" uuid,
                                                  "delete_by" text,
                                                  "product_id" uuid
);
ALTER TABLE "product_activity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "product_eligibility_criteria" (
                                                              "id" uuid NOT NULL,
                                                              "status" character varying(50),
    "earn_type" character varying(50),
    "earn_value" numeric(18,4),
    "earn_period_value" integer NOT NULL,
    "earn_period" character varying(50),
    "require_earning" boolean DEFAULT false NOT NULL,
    "require_equity_contrib" boolean DEFAULT false NOT NULL,
    "equity_contrib_type" character varying(50),
    "contribution_value_from" numeric(18,4) NOT NULL,
    "contribution_value_to" numeric(18,4) NOT NULL,
    "require_security" boolean DEFAULT false NOT NULL,
    "require_other_eligibility_criteria" boolean DEFAULT false NOT NULL,
    "has_eligibility" boolean DEFAULT false NOT NULL,
    "is_draft" boolean DEFAULT false NOT NULL,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200),
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "product_id" uuid NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "created_by_id" uuid NOT NULL,
    "created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "tenant_id" character varying(50)
    );ALTER TABLE "product_eligibility_criteria" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS "security_document" (
                                                   "id" uuid NOT NULL,
                                                   "name" character varying(200) NOT NULL,
    "status" character varying(50) NOT NULL,
    "type" character varying(100),
    "created_by_id" uuid NOT NULL,
    "Created_by" character varying(200) NOT NULL,
    "date_created" timestamp without time zone NOT NULL,
    "last_modified_by_id" uuid,
    "last_modified_by" character varying(200),
    "last_modified_date" timestamp without time zone,
    "approved_by" character varying(200),
    "approved_by_id" uuid,
    "approved_date" timestamp without time zone,
    "tenant_id" text,
    "deleted_date" timestamp without time zone,
    "deleted_by_id" uuid,
    "delete_by" character varying(200)
    );ALTER TABLE "security_document" OWNER TO loanmanagementdb;

-- --
-- -- Name: __EFMigrationsHistory; Type: TABLE; Owner: loanmanagementdb
-- --
-- CREATE TABLE IF NOT EXISTS "__EFMigrationsHistory" (
--    "migrationId" character varying(150) NOT NULL,
--    "productVersion" character varying(32) NOT NULL
-- );ALTER TABLE "__EFMigrationsHistory" OWNER TO loanmanagementdb;

-- Name: AccountingEntry PK_AccountingEntry; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "accounting_entry"
    ADD CONSTRAINT "PK_AccountingEntry" PRIMARY KEY ("id");

-- Name: ChargeAndTax PK_ChargeAndTax; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "charge_and_tax"
    ADD CONSTRAINT "PK_ChargeAndTax" PRIMARY KEY ("id");

-- Name: ChargesTaxesPenalty PK_ChargesTaxesPenalty; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "charges_taxes_penalty"
    ADD CONSTRAINT "PK_ChargesTaxesPenalty" PRIMARY KEY ("id");

-- Name: DisburseLoanDetails PK_DisburseLoanDetails; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "disburse_loan_details"
    ADD CONSTRAINT "PK_DisburseLoanDetails" PRIMARY KEY ("id");

-- Name: EligibilityCriteriaSecurityDoc PK_EligibilityCriteriaSecurityDoc; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "eligibility_criteria_security_doc"
    ADD CONSTRAINT "PK_EligibilityCriteriaSecurityDoc" PRIMARY KEY ("id");

-- Name: InterestAccrualActivity PK_InterestAccrualActivity; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "interest_accrual_activity"
    ADD CONSTRAINT "PK_InterestAccrualActivity" PRIMARY KEY ("id");

-- Name: Loan PK_Loan; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan"
    ADD CONSTRAINT "PK_Loan" PRIMARY KEY ("id");

-- Name: LoanActivity PK_LoanActivity; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_activity"
    ADD CONSTRAINT "PK_LoanActivity" PRIMARY KEY ("id");

-- Name: LoanAsset PK_LoanAsset; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_asset"
    ADD CONSTRAINT "PK_LoanAsset" PRIMARY KEY ("id");

-- Name: LoanDefaulters PK_LoanDefaulters; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_defaulters"
    ADD CONSTRAINT "PK_LoanDefaulters" PRIMARY KEY ("id");

-- Name: LoanReconciliationActivity PK_LoanReconciliationActivity; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_reconciliation_activity"
    ADD CONSTRAINT "PK_LoanReconciliationActivity" PRIMARY KEY ("id");

-- Name: LoanRepaymentActivity PK_LoanRepaymentActivity; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_repayment_activity"
    ADD CONSTRAINT "PK_LoanRepaymentActivity" PRIMARY KEY ("id");

-- Name: LoanRepaymentSchedule PK_LoanRepaymentSchedule; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_repayment_schedule"
    ADD CONSTRAINT "PK_LoanRepaymentSchedule" PRIMARY KEY ("id");

-- Name: LookUpInfo PK_LookUpInfo; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "look_up_info"
    ADD CONSTRAINT "PK_LookUpInfo" PRIMARY KEY ("id");

-- Name: OtherEligibilityReq PK_OtherEligibilityReq; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "other_eligibility_req"
    ADD CONSTRAINT "PK_OtherEligibilityReq" PRIMARY KEY ("id");

-- Name: PricingConfiguration PK_PricingConfiguration; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "pricing_configuration"
    ADD CONSTRAINT "PK_PricingConfiguration" PRIMARY KEY ("id");

-- Name: Product PK_Product; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "product"
    ADD CONSTRAINT "PK_Product" PRIMARY KEY ("id");

-- Name: ProductActivity PK_ProductActivity; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "product_activity"
    ADD CONSTRAINT "PK_ProductActivity" PRIMARY KEY ("id");

-- Name: ProductEligibilityCriteria PK_ProductEligibilityCriteria; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "product_eligibility_criteria"
    ADD CONSTRAINT "PK_ProductEligibilityCriteria" PRIMARY KEY ("id");

-- Name: SecurityDocument PK_SecurityDocument; Type: CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "security_document"
    ADD CONSTRAINT "PK_SecurityDocument" PRIMARY KEY ("id");

-- -- Name: __EFMigrationsHistory PK___EFMigrationsHistory; Type: CONSTRAINT; Owner: loanmanagementdb
-- ALTER TABLE ONLY "__EFMigrationsHistory"
--     ADD CONSTRAINT "PK___EFMigrationsHistory" PRIMARY KEY ("migrationId");

-- Name: IX_AccountingEntry_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_AccountingEntry_ProductId" ON "accounting_entry" USING btree ("product_id");

-- Name: IX_ChargeAndTax_ChargeTaxPenaltyId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_ChargeAndTax_ChargeTaxPenaltyId" ON "charge_and_tax" USING btree ("charge_tax_penalty_id");

-- Name: IX_ChargesTaxesPenalty_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_ChargesTaxesPenalty_ProductId" ON "charges_taxes_penalty" USING btree ("product_id");

-- Name: IX_DisburseLoanDetails_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_DisburseLoanDetails_LoanId" ON "disburse_loan_details" USING btree ("loan_id");

-- Name: IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId" ON "eligibility_criteria_security_doc" USING btree ("other_eligibility_req_id");

-- Name: IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId" ON "eligibility_criteria_security_doc" USING btree ("product_eligibility_criteria_id");

-- Name: IX_EligibilityCriteriaSecurityDoc_SecurityDocId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_SecurityDocId" ON "eligibility_criteria_security_doc" USING btree ("security_doc_id");

-- Name: IX_InterestAccrualActivity_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_InterestAccrualActivity_LoanId" ON "interest_accrual_activity" USING btree ("loan_id");

-- Name: IX_LoanActivity_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_LoanActivity_LoanId" ON "loan_activity" USING btree ("loan_id");

-- Name: IX_LoanAsset_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_LoanAsset_LoanId" ON "loan_asset" USING btree ("loan_id");

-- Name: IX_LoanDefaulters_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE UNIQUE INDEX "IX_LoanDefaulters_LoanId" ON "loan_defaulters" USING btree ("loan_id");

-- Name: IX_LoanReconciliationActivity_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_LoanReconciliationActivity_LoanId" ON "loan_reconciliation_activity" USING btree ("loan_id");

-- Name: IX_LoanRepaymentActivity_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_LoanRepaymentActivity_LoanId" ON "loan_repayment_activity" USING btree ("loan_id");

-- Name: IX_LoanRepaymentSchedule_LoanId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_LoanRepaymentSchedule_LoanId" ON "loan_repayment_schedule" USING btree ("loan_id");

-- Name: IX_Loan_LoanAccount; Type: INDEX; Owner: loanmanagementdb
CREATE UNIQUE INDEX "IX_Loan_LoanAccount" ON "loan" USING btree ("loan_account");

-- Name: IX_Loan_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_Loan_ProductId" ON "loan" USING btree ("product_id");

-- Name: IX_PricingConfiguration_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_PricingConfiguration_ProductId" ON "pricing_configuration" USING btree ("product_id");

-- Name: IX_ProductActivity_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_ProductActivity_ProductId" ON "product_activity" USING btree ("product_id");

-- Name: IX_ProductEligibilityCriteria_ProductId; Type: INDEX; Owner: loanmanagementdb
CREATE INDEX "IX_ProductEligibilityCriteria_ProductId" ON "product_eligibility_criteria" USING btree ("product_id");

-- Name: AccountingEntry FK_AccountingEntry_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "accounting_entry"
    ADD CONSTRAINT "FK_AccountingEntry_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id") ON DELETE CASCADE;

-- Name: ChargeAndTax FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "charge_and_tax"
    ADD CONSTRAINT "FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId" FOREIGN KEY ("charge_tax_penalty_id") REFERENCES "charges_taxes_penalty"("id") ON DELETE CASCADE;

-- Name: ChargesTaxesPenalty FK_ChargesTaxesPenalty_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "charges_taxes_penalty"
    ADD CONSTRAINT "FK_ChargesTaxesPenalty_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id") ON DELETE CASCADE;

-- Name: DisburseLoanDetails FK_DisburseLoanDetails_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "disburse_loan_details"
    ADD CONSTRAINT "FK_DisburseLoanDetails_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli~; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "eligibility_criteria_security_doc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli~" FOREIGN KEY ("other_eligibility_req_id") REFERENCES "other_eligibility_req"("id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P~; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "eligibility_criteria_security_doc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P~" FOREIGN KEY ("product_eligibility_criteria_id") REFERENCES "product_eligibility_criteria"("id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc~; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "eligibility_criteria_security_doc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc~" FOREIGN KEY ("security_doc_id") REFERENCES "security_document"("id") ON DELETE CASCADE;

-- Name: InterestAccrualActivity FK_InterestAccrualActivity_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "interest_accrual_activity"
    ADD CONSTRAINT "FK_InterestAccrualActivity_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanActivity FK_LoanActivity_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_activity"
    ADD CONSTRAINT "FK_LoanActivity_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanAsset FK_LoanAsset_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_asset"
    ADD CONSTRAINT "FK_LoanAsset_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanDefaulters FK_LoanDefaulters_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_defaulters"
    ADD CONSTRAINT "FK_LoanDefaulters_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanReconciliationActivity FK_LoanReconciliationActivity_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_reconciliation_activity"
    ADD CONSTRAINT "FK_LoanReconciliationActivity_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanRepaymentActivity FK_LoanRepaymentActivity_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_repayment_activity"
    ADD CONSTRAINT "FK_LoanRepaymentActivity_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: LoanRepaymentSchedule FK_LoanRepaymentSchedule_Loan_LoanId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan_repayment_schedule"
    ADD CONSTRAINT "FK_LoanRepaymentSchedule_Loan_LoanId" FOREIGN KEY ("loan_id") REFERENCES "loan"("id") ON DELETE CASCADE;

-- Name: Loan FK_Loan_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "loan"
    ADD CONSTRAINT "FK_Loan_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id") ON DELETE CASCADE;

                                                                                                                      -- Name: PricingConfiguration FK_PricingConfiguration_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "pricing_configuration"
    ADD CONSTRAINT "FK_PricingConfiguration_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id") ON DELETE CASCADE;

                                                                                                                                      -- Name: ProductActivity FK_ProductActivity_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "product_activity"
    ADD CONSTRAINT "FK_ProductActivity_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id");

-- Name: ProductEligibilityCriteria FK_ProductEligibilityCriteria_Product_ProductId; Type: FK CONSTRAINT; Owner: loanmanagementdb
ALTER TABLE ONLY "product_eligibility_criteria"
    ADD CONSTRAINT "FK_ProductEligibilityCriteria_Product_ProductId" FOREIGN KEY ("product_id") REFERENCES "product"("id") ON DELETE CASCADE;

-- Name: TABLE "AccountingEntry"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "accounting_entry" TO loanmanagementdb;

-- Name: TABLE "ChargeAndTax"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "charge_and_tax" TO loanmanagementdb;

-- Name: TABLE "ChargesTaxesPenalty"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "charges_taxes_penalty" TO loanmanagementdb;

-- Name: TABLE "DisburseLoanDetails"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "disburse_loan_details" TO loanmanagementdb;

-- Name: TABLE "eligibility_criteria_security_doc"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "eligibility_criteria_security_doc" TO loanmanagementdb;

-- Name: TABLE "InterestAccrualActivity"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "interest_accrual_activity" TO loanmanagementdb;

-- Name: TABLE "Loan"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan" TO loanmanagementdb;

-- Name: TABLE "LoanActivity"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_activity" TO loanmanagementdb;

-- Name: TABLE "LoanAsset"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_asset" TO loanmanagementdb;

-- Name: TABLE "LoanDefaulters"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_defaulters" TO loanmanagementdb;

-- Name: TABLE "LoanReconciliationActivity"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_reconciliation_activity" TO loanmanagementdb;

-- Name: TABLE "LoanRepaymentActivity"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_repayment_activity" TO loanmanagementdb;

-- Name: TABLE "LoanRepaymentSchedule"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "loan_repayment_schedule" TO loanmanagementdb;

-- Name: TABLE "LookUpInfo"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "look_up_info" TO loanmanagementdb;

-- Name: TABLE "OtherEligibilityReq"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "other_eligibility_req" TO loanmanagementdb;

-- Name: TABLE "PricingConfiguration"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "pricing_configuration" TO loanmanagementdb;

-- Name: TABLE "Product"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "product" TO loanmanagementdb;

-- Name: TABLE "ProductActivity"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "product_activity" TO loanmanagementdb;

-- Name: TABLE "ProductEligibilityCriteria"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "product_eligibility_criteria" TO loanmanagementdb;

-- Name: TABLE "SecurityDocument"; Type: ACL; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE "security_document" TO loanmanagementdb;

-- -- Name: TABLE "__EFMigrationsHistory"; Type: ACL; Owner: loanmanagementdb
-- GRANT SELECT,REFERENCES,TRIGGER ON TABLE "__EFMigrationsHistory" TO loanmanagementdb;
