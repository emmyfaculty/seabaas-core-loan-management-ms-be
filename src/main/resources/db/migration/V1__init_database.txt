-- create seabaas schema
CREATE SCHEMA IF NOT EXISTS seabaas;
ALTER SCHEMA seabaas OWNER TO postgres;

COMMENT ON SCHEMA seabaas IS 'standard seabaas schema';

SET default_tablespace = '';
SET default_table_access_method = heap;

-- create loanmanagementdb role
/*create user loanmanagementdb
    superuser
    createdb 
    createrole;
*/
-- tables creation
CREATE TABLE IF NOT EXISTS seabaas."AccountingEntry" (
 "Id" uuid NOT NULL,
 "AccountEvent" character varying(50) NOT NULL,
  "DebitLedger" json,
  "CreditLedger" json,
  "ProductId" uuid NOT NULL,
  "DeletedDate" timestamp without time zone,
  "DeletedById" uuid,
  "DeleteBy" character varying(200),
  "CreatedById" uuid NOT NULL,
  "CreatedBy" character varying(200) NOT NULL,
  "DateCreated" timestamp without time zone NOT NULL,
  "LastModifiedById" uuid,
  "LastModifiedBy" character varying(200),
  "LastModifiedDate" timestamp without time zone,
  "ApprovedBy" character varying(200),
  "ApprovedById" uuid,
  "ApprovedDate" timestamp without time zone,
  "TenantId" text
);
ALTER TABLE seabaas."AccountingEntry" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."ChargeAndTax" (
 "Id" uuid NOT NULL,
 "ChargeType" character varying(50),
 "Charge" integer NOT NULL,
 "Unit" character varying(20),
 "Apply" character varying(200),
 "InitiateChargeDeduction" boolean NOT NULL,
 "ChargeAmountType" text,
 "InitiateChargeAfter" integer NOT NULL,
 "PercentCharge" text,
 "DeductionPattern" text,
 "Period" character varying(50),
 "PeriodNum" integer NOT NULL,
 "PostingFrequency" text,
 "Name" character varying(200),
 "Description" character varying(200),
 "Code" character varying(20),
 "Type" character varying(20),
 "Ledger" json,
 "ChargeTaxJson" json,
 "ChargeTaxPenaltyId" uuid NOT NULL,
 "CreatedById" uuid NOT NULL,
 "CreatedBy" character varying(200) NOT NULL,
 "DateCreated" timestamp without time zone NOT NULL,
 "LastModifiedById" uuid,
 "LastModifiedBy" character varying(200),
 "LastModifiedDate" timestamp without time zone,
 "ApprovedBy" character varying(200),
 "ApprovedById" uuid,
 "ApprovedDate" timestamp without time zone,
 "TenantId" text,
 "DeletedDate" timestamp without time zone,
 "DeletedById" uuid,
 "DeleteBy" character varying(200)
);
ALTER TABLE seabaas."ChargeAndTax" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."ChargesTaxesPenalty" (
 "Id" uuid NOT NULL,
 "ChargeTaxEvent" json,
 "IsPenaltyReq" boolean NOT NULL,
 "BreachPenalty" character varying(200),
 "InterestRate" integer,
 "DeletedDate" timestamp without time zone,
 "DeletedById" uuid,
 "DeleteBy" text,
 "ProductId" uuid NOT NULL
);
ALTER TABLE seabaas."ChargesTaxesPenalty" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."DisburseLoanDetails" (
 "Id" uuid NOT NULL,
 "LoanId" uuid NOT NULL,
 "JournalPostingRequest" json,
 "DisbursementMethod" character varying(50) NOT NULL,
 "JourrnalPostingResponse" json,
 "DisburseDate" timestamp without time zone,
 "CreatedById" uuid NOT NULL,
 "CreatedBy" character varying(50) NOT NULL,
 "DateCreated" timestamp without time zone NOT NULL,
 "LastModifiedById" uuid,
 "LastModifiedBy" character varying(50),
 "LastModifiedDate" timestamp without time zone,
 "ApprovedBy" text,
 "ApprovedById" uuid,
 "ApprovedDate" timestamp without time zone,
 "TenantId" character varying(50) NOT NULL,
 "DeletedDate" timestamp without time zone,
 "DeletedById" uuid,
 "DeleteBy" character varying(100)
);
ALTER TABLE seabaas."DisburseLoanDetails" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."EligibilityCriteriaSecurityDoc" (
  "Id" uuid NOT NULL,
  "SecurityDocId" uuid,
  "ProductEligibilityCriteriaId" uuid NOT NULL,
  "OtherEligibilityReqId" uuid,
  "Value" numeric(18,4),
  "Unit" character varying(50),
  "SecurityDocName" character varying(200),
  "OtherEligibilityReqJson" json,
  "ProductId" uuid,
  "Type" text
);
ALTER TABLE seabaas."EligibilityCriteriaSecurityDoc" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."InterestAccrualActivity" (
"Id" uuid NOT NULL,
"LoanId" uuid NOT NULL,
"InterestAccrual" numeric,
"IsInterestAccrualRepaymentSuccessful" boolean,
"InterestAccrualReferenceId" text,
"Action" text,
"Comment" text,
"CreatedById" uuid NOT NULL,
"CreatedBy" text,
"DateCreated" timestamp without time zone NOT NULL,
"LastModifiedById" uuid,
"LastModifiedBy" text,
"LastModifiedDate" timestamp without time zone,
"TenantId" text,
"DeletedDate" timestamp without time zone,
"DeletedById" uuid,
"DeleteBy" text,
"Request" text,
"Response" text
);
ALTER TABLE seabaas."InterestAccrualActivity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."Loan" (
  "Id" uuid NOT NULL,
  "ProductId" uuid,
  "CustomerName" character varying(100) NOT NULL,
  "CustomerId" character varying(100) NOT NULL,
  "AcctNo" character varying(20) NOT NULL,
  "BVN" character varying(20) NOT NULL,
  "ProductPurpose" character varying(100),
  "Principal" numeric(18,4),
  "InterestRate" integer,
  "TenorValue" integer,
  "TenorPeriod" character varying(20),
  "IsMoratoriumReq" boolean,
  "MoratoriumValue" integer,
  "MoratoriumPeriod" character varying(50),
  "MoratoriumDuration" character varying(50),
  "IsGraceReq" boolean,
  "GraceValue" integer,
  "GracePeriod" character varying(20),
  "DisburseMethd" character varying(50),
  "DisburseAcct" character varying(50),
  "DisburseDate" timestamp without time zone,
  "OtherAcctNo" character varying(50),
  "IsDisburseNotReq" boolean,
  "NotificationChannel" character varying(200),
  "RepaymentChannel" character varying(200),
  "RepaymentSource" character varying(200),
  "RepaymentAcct" character varying(200),
  "Status" character varying(20),
  "TenantId" text,
  "CreatedBy" character varying(200) NOT NULL,
  "CreatedById" uuid NOT NULL,
  "DateCreated" timestamp without time zone NOT NULL,
  "LastModifiedById" uuid,
  "LastModifiedBy" character varying(200),
  "LastModifiedDate" timestamp without time zone,
  "ApprovedBy" character varying(200),
  "ApprovedById" uuid,
  "ApprovedDate" timestamp without time zone,
  "DeletedDate" timestamp without time zone,
  "DeletedById" uuid,
  "DeleteBy" character varying(200),
  "RequestStatus" text,
  "EquityContribution" numeric,
  "RepaymentFrequency" character varying(200),
  "RepaymentFrequencyPeriod" character varying(200),
  "RepaymentFrequencyStartDate" text,
  "RepaymentFrequencyValue" text,
  "RepaymentPattern" character varying(200),
  "DisbursementAccountLedgerId" character varying(50) DEFAULT ''::character varying,
  "CustomerCategory" character varying(100) DEFAULT 'Individual'::character varying NOT NULL,
  "LoanAccount" character varying(50) DEFAULT ''::character varying NOT NULL,
  "OldData" text,
  "IsNotificationEnabled" boolean DEFAULT false NOT NULL,
  "SupportingDocument" text
);
ALTER TABLE seabaas."Loan" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanActivity" (
 "Id" uuid NOT NULL,
 "CommentText" text,
 "Action" character varying(50),
 "LoanId" uuid NOT NULL,
 "CreatedById" uuid NOT NULL,
 "CreatedBy" character varying(200) NOT NULL,
 "DateCreated" timestamp without time zone NOT NULL,
 "LastModifiedById" uuid,
 "LastModifiedBy" character varying(200) DEFAULT ''::text,
 "LastModifiedDate" timestamp without time zone,
 "ApprovedBy" character varying(200) DEFAULT ''::text,
 "ApprovedById" uuid,
 "ApprovedDate" timestamp without time zone,
 "TenantId" text,
 "DeletedDate" timestamp without time zone,
 "DeletedById" uuid,
 "DeleteBy" character varying(200) DEFAULT ''::text
);
ALTER TABLE seabaas."LoanActivity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanAsset" (
  "Id" uuid NOT NULL,
  "LoanId" uuid NOT NULL,
  "AssetId" uuid NOT NULL,
  "AssetName" character varying(50) NOT NULL,
  "AssetValue" numeric(18,4) NOT NULL,
  "Address" character varying(100),
  "FileName" character varying(255),
  "FileUrl" character varying(150) NOT NULL
);
ALTER TABLE seabaas."LoanAsset" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanDefaulters" (
 "Id" uuid NOT NULL,
 "LoanId" uuid NOT NULL,
 "NoOfDayDefaulted" integer NOT NULL,
 "CreatedById" uuid NOT NULL,
 "CreatedBy" text,
 "DateCreated" timestamp without time zone NOT NULL,
 "LastModifiedById" uuid,
 "LastModifiedBy" text,
 "LastModifiedDate" timestamp without time zone,
 "ApprovedBy" text,
 "ApprovedById" uuid,
 "ApprovedDate" timestamp without time zone,
 "PenaltyCharges" numeric,
 "TenantId" text,
 "DefaultedInterestAmount" numeric DEFAULT 0.0 NOT NULL,
 "DefaultedPrincipalAmount" numeric DEFAULT 0.0 NOT NULL
);
ALTER TABLE seabaas."LoanDefaulters" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanReconciliationActivity" (
   "Id" uuid NOT NULL,
   "Comment" text NOT NULL,
   "LoanId" uuid NOT NULL,
   "JournalEntryResponseForPrincipal" text,
   "JournalEntryResponseForInterest" text,
   "JournalEntryResponseForPenalty" text,
   "LoanRepaymentJsonResponse" text NOT NULL,
   "IsPrincipalReconciled" boolean NOT NULL,
   "IsInterestReconciled" boolean NOT NULL,
   "IsPenaltyReconciled" boolean NOT NULL,
   "CreatedById" uuid NOT NULL,
   "CreatedBy" text,
   "DateCreated" timestamp without time zone NOT NULL,
   "LastModifiedById" uuid,
   "LastModifiedBy" text,
   "LastModifiedDate" timestamp without time zone,
   "TenantId" text,
   "DeletedDate" timestamp without time zone,
   "DeletedById" uuid,
   "DeleteBy" text,
   "InterestAmountCalculated" numeric,
   "InterestAmountCredited" numeric,
   "InterestAmountDebited" numeric,
   "PenaltyAmountCalculated" numeric,
   "PenaltyAmountCredited" numeric,
   "PenaltyAmountDebited" numeric,
   "PrincipalAmountCalculated" numeric,
   "PrincipalAmountCredited" numeric,
   "PrincipalAmountDebited" numeric,
   "InterestAccrualCalculated" numeric DEFAULT 0.0 NOT NULL,
   "InterestAccrualCredited" numeric DEFAULT 0.0 NOT NULL,
   "InterestAccrualDebited" numeric DEFAULT 0.0 NOT NULL,
   "IsInterestAccrualReconciled" boolean DEFAULT false NOT NULL,
   "JournalEntryResponseForInterestAccrual" text
);
ALTER TABLE seabaas."LoanReconciliationActivity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanRepaymentActivity" (
   "Id" uuid NOT NULL,
   "Comment" text NOT NULL,
   "Action" text NOT NULL,
   "LoanId" uuid NOT NULL,
   "CreatedById" uuid,
   "CreatedBy" text,
   "DateCreated" timestamp without time zone,
   "LastModifiedById" uuid,
   "LastModifiedBy" text,
   "LastModifiedDate" timestamp without time zone,
   "TenantId" text,
   "DeletedDate" timestamp without time zone,
   "DeletedById" uuid,
   "DeleteBy" text,
   "EMI" numeric,
   "IsPrincipalRepaymentSuccessful" boolean DEFAULT false NOT NULL,
   "Interest" numeric,
   "OutstandingPrincipalAtTheBeginning" numeric,
   "OutstandingPrincipalAtTheEnd" numeric,
   "PrincipalComponent" numeric,
   "IsPaymentCalculationCompleted" boolean DEFAULT false NOT NULL,
   "InterestReferenceId" text,
   "IsInterestRepaymentSuccessful" boolean DEFAULT false NOT NULL,
   "IsPenaltyRepaymentSuccessful" boolean,
   "PenaltyReferenceId" text,
   "PrincipalReferenceId" text,
   "PenaltyAmountPaid" numeric
);
ALTER TABLE seabaas."LoanRepaymentActivity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LoanRepaymentSchedule" (
   "Id" uuid NOT NULL,
   "LoanId" uuid,
   "ScheduleData" json NOT NULL,
   "DeletedDate" timestamp without time zone,
   "DeletedById" uuid,
   "DeleteBy" character varying(100),
   "CreatedById" uuid NOT NULL,
   "CreatedBy" character varying(50) NOT NULL,
   "DateCreated" timestamp without time zone NOT NULL,
   "LastModifiedById" uuid,
   "LastModifiedBy" character varying(50),
   "LastModifiedDate" timestamp without time zone,
   "TenantId" character varying(50) NOT NULL
);
ALTER TABLE seabaas."LoanRepaymentSchedule" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."LookUpInfo" (
   "Id" uuid NOT NULL,
   "Name" character varying(50) NOT NULL,
   "Type" character varying(255)
);
ALTER TABLE seabaas."LookUpInfo" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."OtherEligibilityReq" (
 "Id" uuid NOT NULL,
 "Title" character varying(200) NOT NULL,
 "Status" character varying(50),
 "Description" character varying(250),
 "AcceptedFormat" text,
 "IsDocRequired" boolean DEFAULT false NOT NULL,
 "PeriodValue" integer NOT NULL,
 "Period" character varying(50),
 "CreatedById" uuid NOT NULL,
 "CreatedBy" character varying(200) NOT NULL,
 "DateCreated" timestamp without time zone NOT NULL,
 "LastModifiedById" uuid,
 "LastModifiedBy" character varying(200),
 "LastModifiedDate" timestamp without time zone,
 "ApprovedBy" character varying(200),
 "ApprovedById" uuid,
 "ApprovedDate" timestamp without time zone,
 "TenantId" text,
 "DeletedDate" timestamp without time zone,
 "DeletedById" uuid,
 "DeleteBy" character varying(200)
);
ALTER TABLE seabaas."OtherEligibilityReq" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."PricingConfiguration" (
  "Id" uuid NOT NULL,
  "IntCalcMethod" character varying(50) NOT NULL,
  "IntComputeDays" character varying(100),
  "IntRateConfigBand" json,
  "DeletedDate" timestamp without time zone,
  "DeletedById" uuid,
  "DeleteBy" character varying(200),
  "ProductId" uuid NOT NULL
);
ALTER TABLE seabaas."PricingConfiguration" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."Product" (
"Id" uuid NOT NULL,
"Name" character varying(50) NOT NULL,
"Description" character varying(255),
"Code" character varying(15),
"Type" character varying(50),
"TypeId" uuid,
"Category" character varying(100),
"CategoryId" uuid,
"SubCategory" character varying(100),
"SubCategoryId" uuid,
"Currency" character varying(10) NOT NULL,
"CurrencyId" uuid NOT NULL,
"MaxLoanTenure" integer NOT NULL,
"MaxLoanTenurePeriod" character varying(50) NOT NULL,
"MinLoanTenure" integer NOT NULL,
"MinLoanTenurePeriod" character varying(50) NOT NULL,
"MinLoanPrincipal" numeric(18,4) DEFAULT 0.0 NOT NULL,
"MaxLoanPrincipal" numeric(18,4) DEFAULT 0.0 NOT NULL,
"MinInterestRate" integer DEFAULT 0 NOT NULL,
"MaxInterestRate" integer DEFAULT 0 NOT NULL,
"AllowMultipleReq" boolean DEFAULT false NOT NULL,
"IsDraft" boolean DEFAULT false NOT NULL,
"Status" character varying(50),
"RequestStatus" text,
"CreatedById" uuid NOT NULL,
"CreatedBy" character varying(200) NOT NULL,
"DateCreated" timestamp without time zone NOT NULL,
"LastModifiedById" uuid,
"LastModifiedBy" character varying(200),
"LastModifiedDate" timestamp without time zone,
"ApprovedBy" character varying(200),
"ApprovedById" uuid,
"ApprovedDate" timestamp without time zone,
"TenantId" text,
"DeletedDate" timestamp without time zone,
"DeletedById" uuid,
"DeleteBy" character varying(200),
"CurrentStep" integer NOT NULL,
"CustomerCategory" character varying(50),
"IsNotificationEnabled" boolean DEFAULT false NOT NULL,
"OldData" text,
"SupportingDocument" text
);
ALTER TABLE seabaas."Product" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."ProductActivity" (
  "Id" uuid NOT NULL,
  "Comment" text,
  "Action" text,
  "CreatedById" uuid NOT NULL,
  "CreatedBy" text,
  "DateCreated" timestamp without time zone NOT NULL,
  "LastModifiedById" uuid,
  "LastModifiedBy" text,
  "LastModifiedDate" timestamp without time zone,
  "ApprovedBy" text,
  "ApprovedById" uuid,
  "ApprovedDate" timestamp without time zone,
  "TenantId" text,
  "DeletedDate" timestamp without time zone,
  "DeletedById" uuid,
  "DeleteBy" text,
  "ProductId" uuid
);
ALTER TABLE seabaas."ProductActivity" OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS seabaas."ProductEligibilityCriteria" (
   "Id" uuid NOT NULL,
   "Status" character varying(50),
   "EarnType" character varying(50),
   "EarnValue" numeric(18,4),
   "EarnPeriodValue" integer NOT NULL,
   "EarnPeriod" character varying(50),
   "RequireEarning" boolean DEFAULT false NOT NULL,
   "RequireEquityContrib" boolean DEFAULT false NOT NULL,
   "EquityContribType" character varying(50),
   "ContributionValueFrom" numeric(18,4) NOT NULL,
   "ContributionValueTo" numeric(18,4) NOT NULL,
   "RequireSecurity" boolean DEFAULT false NOT NULL,
   "RequireOtherEligibilityCriteria" boolean DEFAULT false NOT NULL,
   "HasEligibility" boolean DEFAULT false NOT NULL,
   "IsDraft" boolean DEFAULT false NOT NULL,
   "DeletedDate" timestamp without time zone,
   "DeletedById" uuid,
   "DeleteBy" character varying(200),
   "ApprovedBy" character varying(200),
   "ApprovedById" uuid,
   "ApprovedDate" timestamp without time zone,
   "ProductId" uuid NOT NULL,
   "LastModifiedById" uuid,
   "LastModifiedBy" character varying(200),
   "LastModifiedDate" timestamp without time zone,
   "CreatedById" uuid NOT NULL,
   "CreatedBy" character varying(200) NOT NULL,
   "DateCreated" timestamp without time zone NOT NULL,
   "TenantId" character varying(50)
);ALTER TABLE seabaas."ProductEligibilityCriteria" OWNER TO loanmanagementdb;

--
-- Name: SecurityDocument; Type: TABLE; Schema: seabaas; Owner: loanmanagementdb
--

CREATE TABLE IF NOT EXISTS seabaas."SecurityDocument" (
   "Id" uuid NOT NULL,
   "Name" character varying(200) NOT NULL,
   "Status" character varying(50) NOT NULL,
   "Type" character varying(100),
   "CreatedById" uuid NOT NULL,
   "CreatedBy" character varying(200) NOT NULL,
   "DateCreated" timestamp without time zone NOT NULL,
   "LastModifiedById" uuid,
   "LastModifiedBy" character varying(200),
   "LastModifiedDate" timestamp without time zone,
   "ApprovedBy" character varying(200),
   "ApprovedById" uuid,
   "ApprovedDate" timestamp without time zone,
   "TenantId" text,
   "DeletedDate" timestamp without time zone,
   "DeletedById" uuid,
   "DeleteBy" character varying(200)
);ALTER TABLE seabaas."SecurityDocument" OWNER TO loanmanagementdb;

--
-- Name: __EFMigrationsHistory; Type: TABLE; Schema: seabaas; Owner: loanmanagementdb
--
CREATE TABLE IF NOT EXISTS seabaas."__EFMigrationsHistory" (
   "MigrationId" character varying(150) NOT NULL,
   "ProductVersion" character varying(32) NOT NULL
);ALTER TABLE seabaas."__EFMigrationsHistory" OWNER TO loanmanagementdb;

-- Name: AccountingEntry PK_AccountingEntry; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."AccountingEntry"
    ADD CONSTRAINT "PK_AccountingEntry" PRIMARY KEY ("Id");

-- Name: ChargeAndTax PK_ChargeAndTax; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ChargeAndTax"
    ADD CONSTRAINT "PK_ChargeAndTax" PRIMARY KEY ("Id");

-- Name: ChargesTaxesPenalty PK_ChargesTaxesPenalty; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ChargesTaxesPenalty"
    ADD CONSTRAINT "PK_ChargesTaxesPenalty" PRIMARY KEY ("Id");

-- Name: DisburseLoanDetails PK_DisburseLoanDetails; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."DisburseLoanDetails"
    ADD CONSTRAINT "PK_DisburseLoanDetails" PRIMARY KEY ("Id");

-- Name: EligibilityCriteriaSecurityDoc PK_EligibilityCriteriaSecurityDoc; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."EligibilityCriteriaSecurityDoc"
    ADD CONSTRAINT "PK_EligibilityCriteriaSecurityDoc" PRIMARY KEY ("Id");

-- Name: InterestAccrualActivity PK_InterestAccrualActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."InterestAccrualActivity"
    ADD CONSTRAINT "PK_InterestAccrualActivity" PRIMARY KEY ("Id");

-- Name: Loan PK_Loan; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."Loan"
    ADD CONSTRAINT "PK_Loan" PRIMARY KEY ("Id");

-- Name: LoanActivity PK_LoanActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanActivity"
    ADD CONSTRAINT "PK_LoanActivity" PRIMARY KEY ("Id");

-- Name: LoanAsset PK_LoanAsset; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanAsset"
    ADD CONSTRAINT "PK_LoanAsset" PRIMARY KEY ("Id");
    
-- Name: LoanDefaulters PK_LoanDefaulters; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanDefaulters"
    ADD CONSTRAINT "PK_LoanDefaulters" PRIMARY KEY ("Id");

-- Name: LoanReconciliationActivity PK_LoanReconciliationActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanReconciliationActivity"
    ADD CONSTRAINT "PK_LoanReconciliationActivity" PRIMARY KEY ("Id");

-- Name: LoanRepaymentActivity PK_LoanRepaymentActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanRepaymentActivity"
    ADD CONSTRAINT "PK_LoanRepaymentActivity" PRIMARY KEY ("Id");

-- Name: LoanRepaymentSchedule PK_LoanRepaymentSchedule; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanRepaymentSchedule"
    ADD CONSTRAINT "PK_LoanRepaymentSchedule" PRIMARY KEY ("Id");

-- Name: LookUpInfo PK_LookUpInfo; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LookUpInfo"
    ADD CONSTRAINT "PK_LookUpInfo" PRIMARY KEY ("Id");

-- Name: OtherEligibilityReq PK_OtherEligibilityReq; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."OtherEligibilityReq"
    ADD CONSTRAINT "PK_OtherEligibilityReq" PRIMARY KEY ("Id");

-- Name: PricingConfiguration PK_PricingConfiguration; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."PricingConfiguration"
    ADD CONSTRAINT "PK_PricingConfiguration" PRIMARY KEY ("Id");

-- Name: Product PK_Product; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."Product"
    ADD CONSTRAINT "PK_Product" PRIMARY KEY ("Id");

-- Name: ProductActivity PK_ProductActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ProductActivity"
    ADD CONSTRAINT "PK_ProductActivity" PRIMARY KEY ("Id");

-- Name: ProductEligibilityCriteria PK_ProductEligibilityCriteria; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ProductEligibilityCriteria"
    ADD CONSTRAINT "PK_ProductEligibilityCriteria" PRIMARY KEY ("Id");

-- Name: SecurityDocument PK_SecurityDocument; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."SecurityDocument"
    ADD CONSTRAINT "PK_SecurityDocument" PRIMARY KEY ("Id");

-- Name: __EFMigrationsHistory PK___EFMigrationsHistory; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."__EFMigrationsHistory"
    ADD CONSTRAINT "PK___EFMigrationsHistory" PRIMARY KEY ("MigrationId");

-- Name: IX_AccountingEntry_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_AccountingEntry_ProductId" ON seabaas."AccountingEntry" USING btree ("ProductId");

-- Name: IX_ChargeAndTax_ChargeTaxPenaltyId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_ChargeAndTax_ChargeTaxPenaltyId" ON seabaas."ChargeAndTax" USING btree ("ChargeTaxPenaltyId");

-- Name: IX_ChargesTaxesPenalty_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_ChargesTaxesPenalty_ProductId" ON seabaas."ChargesTaxesPenalty" USING btree ("ProductId");
-- TOC entry 4345 (class 1259 OID 94400)
-- Name: IX_DisburseLoanDetails_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
--

CREATE INDEX "IX_DisburseLoanDetails_LoanId" ON seabaas."DisburseLoanDetails" USING btree ("LoanId");

-- Name: IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId" ON seabaas."EligibilityCriteriaSecurityDoc" USING btree ("OtherEligibilityReqId");

-- Name: IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId" ON seabaas."EligibilityCriteriaSecurityDoc" USING btree ("ProductEligibilityCriteriaId");

-- Name: IX_EligibilityCriteriaSecurityDoc_SecurityDocId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_EligibilityCriteriaSecurityDoc_SecurityDocId" ON seabaas."EligibilityCriteriaSecurityDoc" USING btree ("SecurityDocId");
    
-- Name: IX_InterestAccrualActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_InterestAccrualActivity_LoanId" ON seabaas."InterestAccrualActivity" USING btree ("LoanId");

-- Name: IX_LoanActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_LoanActivity_LoanId" ON seabaas."LoanActivity" USING btree ("LoanId");

-- Name: IX_LoanAsset_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_LoanAsset_LoanId" ON seabaas."LoanAsset" USING btree ("LoanId");

-- Name: IX_LoanDefaulters_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE UNIQUE INDEX "IX_LoanDefaulters_LoanId" ON seabaas."LoanDefaulters" USING btree ("LoanId");

-- Name: IX_LoanReconciliationActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_LoanReconciliationActivity_LoanId" ON seabaas."LoanReconciliationActivity" USING btree ("LoanId");

-- Name: IX_LoanRepaymentActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_LoanRepaymentActivity_LoanId" ON seabaas."LoanRepaymentActivity" USING btree ("LoanId");

-- Name: IX_LoanRepaymentSchedule_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_LoanRepaymentSchedule_LoanId" ON seabaas."LoanRepaymentSchedule" USING btree ("LoanId");

-- Name: IX_Loan_LoanAccount; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE UNIQUE INDEX "IX_Loan_LoanAccount" ON seabaas."Loan" USING btree ("LoanAccount");

-- Name: IX_Loan_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_Loan_ProductId" ON seabaas."Loan" USING btree ("ProductId");

-- Name: IX_PricingConfiguration_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_PricingConfiguration_ProductId" ON seabaas."PricingConfiguration" USING btree ("ProductId");

-- Name: IX_ProductActivity_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_ProductActivity_ProductId" ON seabaas."ProductActivity" USING btree ("ProductId");

-- Name: IX_ProductEligibilityCriteria_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX "IX_ProductEligibilityCriteria_ProductId" ON seabaas."ProductEligibilityCriteria" USING btree ("ProductId");

-- Name: AccountingEntry FK_AccountingEntry_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."AccountingEntry"
    ADD CONSTRAINT "FK_AccountingEntry_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id") ON DELETE CASCADE;

-- Name: ChargeAndTax FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ChargeAndTax"
    ADD CONSTRAINT "FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId" FOREIGN KEY ("ChargeTaxPenaltyId") REFERENCES seabaas."ChargesTaxesPenalty"("Id") ON DELETE CASCADE;

-- Name: ChargesTaxesPenalty FK_ChargesTaxesPenalty_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ChargesTaxesPenalty"
    ADD CONSTRAINT "FK_ChargesTaxesPenalty_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id") ON DELETE CASCADE;

-- Name: DisburseLoanDetails FK_DisburseLoanDetails_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."DisburseLoanDetails"
    ADD CONSTRAINT "FK_DisburseLoanDetails_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli~; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."EligibilityCriteriaSecurityDoc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli~" FOREIGN KEY ("OtherEligibilityReqId") REFERENCES seabaas."OtherEligibilityReq"("Id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P~; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."EligibilityCriteriaSecurityDoc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P~" FOREIGN KEY ("ProductEligibilityCriteriaId") REFERENCES seabaas."ProductEligibilityCriteria"("Id") ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc~; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."EligibilityCriteriaSecurityDoc"
    ADD CONSTRAINT "FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc~" FOREIGN KEY ("SecurityDocId") REFERENCES seabaas."SecurityDocument"("Id") ON DELETE CASCADE;

-- Name: InterestAccrualActivity FK_InterestAccrualActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."InterestAccrualActivity"
    ADD CONSTRAINT "FK_InterestAccrualActivity_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;

-- Name: LoanActivity FK_LoanActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanActivity"
    ADD CONSTRAINT "FK_LoanActivity_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;

-- Name: LoanAsset FK_LoanAsset_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanAsset"
    ADD CONSTRAINT "FK_LoanAsset_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;

-- Name: LoanDefaulters FK_LoanDefaulters_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanDefaulters"
    ADD CONSTRAINT "FK_LoanDefaulters_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;

-- Name: LoanReconciliationActivity FK_LoanReconciliationActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanReconciliationActivity"
    ADD CONSTRAINT "FK_LoanReconciliationActivity_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;
                                                                                                                                
-- Name: LoanRepaymentActivity FK_LoanRepaymentActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanRepaymentActivity"
    ADD CONSTRAINT "FK_LoanRepaymentActivity_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;
                                                                                                                           
-- Name: LoanRepaymentSchedule FK_LoanRepaymentSchedule_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."LoanRepaymentSchedule"
    ADD CONSTRAINT "FK_LoanRepaymentSchedule_Loan_LoanId" FOREIGN KEY ("LoanId") REFERENCES seabaas."Loan"("Id") ON DELETE CASCADE;
                                                                                                                           
-- Name: Loan FK_Loan_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."Loan"
    ADD CONSTRAINT "FK_Loan_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id") ON DELETE CASCADE;

                                                                                                                      -- Name: PricingConfiguration FK_PricingConfiguration_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."PricingConfiguration"
    ADD CONSTRAINT "FK_PricingConfiguration_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id") ON DELETE CASCADE;

                                                                                                                                      -- Name: ProductActivity FK_ProductActivity_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ProductActivity"
    ADD CONSTRAINT "FK_ProductActivity_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id");

-- Name: ProductEligibilityCriteria FK_ProductEligibilityCriteria_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY seabaas."ProductEligibilityCriteria"
    ADD CONSTRAINT "FK_ProductEligibilityCriteria_Product_ProductId" FOREIGN KEY ("ProductId") REFERENCES seabaas."Product"("Id") ON DELETE CASCADE;

-- Name: TABLE "AccountingEntry"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."AccountingEntry" TO loanmanagementdb;

-- Name: TABLE "ChargeAndTax"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."ChargeAndTax" TO loanmanagementdb;

-- Name: TABLE "ChargesTaxesPenalty"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."ChargesTaxesPenalty" TO loanmanagementdb;

-- Name: TABLE "DisburseLoanDetails"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."DisburseLoanDetails" TO loanmanagementdb;

-- Name: TABLE "EligibilityCriteriaSecurityDoc"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."EligibilityCriteriaSecurityDoc" TO loanmanagementdb;

-- Name: TABLE "InterestAccrualActivity"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."InterestAccrualActivity" TO loanmanagementdb;

-- Name: TABLE "Loan"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."Loan" TO loanmanagementdb;

-- Name: TABLE "LoanActivity"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanActivity" TO loanmanagementdb;

-- Name: TABLE "LoanAsset"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanAsset" TO loanmanagementdb;

-- Name: TABLE "LoanDefaulters"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanDefaulters" TO loanmanagementdb;

-- Name: TABLE "LoanReconciliationActivity"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanReconciliationActivity" TO loanmanagementdb;

-- Name: TABLE "LoanRepaymentActivity"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanRepaymentActivity" TO loanmanagementdb;

-- Name: TABLE "LoanRepaymentSchedule"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LoanRepaymentSchedule" TO loanmanagementdb;

-- Name: TABLE "LookUpInfo"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."LookUpInfo" TO loanmanagementdb;

-- Name: TABLE "OtherEligibilityReq"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."OtherEligibilityReq" TO loanmanagementdb;

-- Name: TABLE "PricingConfiguration"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."PricingConfiguration" TO loanmanagementdb;

-- Name: TABLE "Product"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."Product" TO loanmanagementdb;

-- Name: TABLE "ProductActivity"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."ProductActivity" TO loanmanagementdb;

-- Name: TABLE "ProductEligibilityCriteria"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."ProductEligibilityCriteria" TO loanmanagementdb;

-- Name: TABLE "SecurityDocument"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."SecurityDocument" TO loanmanagementdb;

-- Name: TABLE "__EFMigrationsHistory"; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE seabaas."__EFMigrationsHistory" TO loanmanagementdb;
