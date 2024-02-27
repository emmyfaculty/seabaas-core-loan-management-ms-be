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
CREATE TABLE IF NOT EXISTS AccountingEntry (
                                                       Id uuid NOT NULL,
                                                       AccountEvent character varying(50) NOT NULL,
    DebitLedger json,
    CreditLedger json,
    ProductId uuid NOT NULL,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200),
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text
    );
ALTER TABLE AccountingEntry OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS ChargeAndTax (
                                                    Id uuid NOT NULL,
                                                    ChargeType character varying(50),
    Charge integer NOT NULL,
    Unit character varying(20),
    Apply character varying(200),
    InitiateChargeDeduction boolean NOT NULL,
    ChargeAmountType text,
    InitiateChargeAfter integer NOT NULL,
    PercentCharge text,
    DeductionPattern text,
    Period character varying(50),
    PeriodNum integer NOT NULL,
    PostingFrequency text,
    Name character varying(200),
    Description character varying(200),
    Code character varying(20),
    Type character varying(20),
    Ledger json,
    ChargeTaxJson json,
    ChargeTaxPenaltyId uuid NOT NULL,
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200)
    );
ALTER TABLE ChargeAndTax OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS ChargesTaxesPenalty (
                                                           Id uuid NOT NULL,
                                                           ChargeTaxEvent json,
                                                           IsPenaltyReq boolean NOT NULL,
                                                           BreachPenalty character varying(200),
    InterestRate integer,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy text,
    ProductId uuid NOT NULL
    );
ALTER TABLE ChargesTaxesPenalty OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS DisburseLoanDetails (
                                                           Id uuid NOT NULL,
                                                           LoanId uuid NOT NULL,
                                                           JournalPostingRequest json,
                                                           DisbursementMethod character varying(50) NOT NULL,
    JourrnalPostingResponse json,
    DisburseDate timestamp without time zone,
    CreatedById uuid NOT NULL,
    CreatedBy character varying(50) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(50),
    LastModifiedDate timestamp without time zone,
    ApprovedBy text,
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId character varying(50) NOT NULL,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(100)
    );
ALTER TABLE DisburseLoanDetails OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS EligibilityCriteriaSecurityDoc (
                                                                      Id uuid NOT NULL,
                                                                      SecurityDocId uuid,
                                                                      ProductEligibilityCriteriaId uuid NOT NULL,
                                                                      OtherEligibilityReqId uuid,
                                                                      Value numeric(18,4),
    Unit character varying(50),
    SecurityDocName character varying(200),
    OtherEligibilityReqJson json,
    ProductId uuid,
    Type text
    );
ALTER TABLE EligibilityCriteriaSecurityDoc OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS InterestAccrualActivity (
                                                               Id uuid NOT NULL,
                                                               LoanId uuid NOT NULL,
                                                               InterestAccrual numeric,
                                                               IsInterestAccrualRepaymentSuccessful boolean,
                                                               InterestAccrualReferenceId text,
                                                               Action text,
                                                               Comment text,
                                                               CreatedById uuid NOT NULL,
                                                               CreatedBy text,
                                                               DateCreated timestamp without time zone NOT NULL,
                                                               LastModifiedById uuid,
                                                               LastModifiedBy text,
                                                               LastModifiedDate timestamp without time zone,
                                                               TenantId text,
                                                               DeletedDate timestamp without time zone,
                                                               DeletedById uuid,
                                                               DeleteBy text,
                                                               Request text,
                                                               Response text
);
ALTER TABLE InterestAccrualActivity OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS Loan (
                                            Id uuid NOT NULL,
                                            ProductId uuid,
                                            CustomerName character varying(100) NOT NULL,
    CustomerId character varying(100) NOT NULL,
    AcctNo character varying(20) NOT NULL,
    BVN character varying(20) NOT NULL,
    ProductPurpose character varying(100),
    Principal numeric(18,4),
    InterestRate integer,
    TenorValue integer,
    TenorPeriod character varying(20),
    IsMoratoriumReq boolean,
    MoratoriumValue integer,
    MoratoriumPeriod character varying(50),
    MoratoriumDuration character varying(50),
    IsGraceReq boolean,
    GraceValue integer,
    GracePeriod character varying(20),
    DisburseMethd character varying(50),
    DisburseAcct character varying(50),
    DisburseDate timestamp without time zone,
    OtherAcctNo character varying(50),
    IsDisburseNotReq boolean,
    NotificationChannel character varying(200),
    RepaymentChannel character varying(200),
    RepaymentSource character varying(200),
    RepaymentAcct character varying(200),
    Status character varying(20),
    TenantId text,
    CreatedBy character varying(200) NOT NULL,
    CreatedById uuid NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200),
    RequestStatus text,
    EquityContribution numeric,
    RepaymentFrequency character varying(200),
    RepaymentFrequencyPeriod character varying(200),
    RepaymentFrequencyStartDate text,
    RepaymentFrequencyValue text,
    RepaymentPattern character varying(200),
    DisbursementAccountLedgerId character varying(50) DEFAULT ''::character varying,
    CustomerCategory character varying(100) DEFAULT 'Individual'::character varying NOT NULL,
    LoanAccount character varying(50) DEFAULT ''::character varying NOT NULL,
    OldData text,
    IsNotificationEnabled boolean DEFAULT false NOT NULL,
    SupportingDocument text
    );
ALTER TABLE Loan OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanActivity (
                                                    Id uuid NOT NULL,
                                                    CommentText text,
                                                    Action character varying(50),
    LoanId uuid NOT NULL,
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200) DEFAULT ''::text,
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200) DEFAULT ''::text,
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200) DEFAULT ''::text
    );
ALTER TABLE LoanActivity OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanAsset (
                                                 Id uuid NOT NULL,
                                                 LoanId uuid NOT NULL,
                                                 AssetId uuid NOT NULL,
                                                 AssetName character varying(50) NOT NULL,
    AssetValue numeric(18,4) NOT NULL,
    Address character varying(100),
    FileName character varying(255),
    FileUrl character varying(150) NOT NULL
    );
ALTER TABLE LoanAsset OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanDefaulters (
                                                      Id uuid NOT NULL,
                                                      LoanId uuid NOT NULL,
                                                      NoOfDayDefaulted integer NOT NULL,
                                                      CreatedById uuid NOT NULL,
                                                      CreatedBy text,
                                                      DateCreated timestamp without time zone NOT NULL,
                                                      LastModifiedById uuid,
                                                      LastModifiedBy text,
                                                      LastModifiedDate timestamp without time zone,
                                                      ApprovedBy text,
                                                      ApprovedById uuid,
                                                      ApprovedDate timestamp without time zone,
                                                      PenaltyCharges numeric,
                                                      TenantId text,
                                                      DefaultedInterestAmount numeric DEFAULT 0.0 NOT NULL,
                                                      DefaultedPrincipalAmount numeric DEFAULT 0.0 NOT NULL
);
ALTER TABLE LoanDefaulters OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanReconciliationActivity (
                                                                  Id uuid NOT NULL,
                                                                  Comment text NOT NULL,
                                                                  LoanId uuid NOT NULL,
                                                                  JournalEntryResponseForPrincipal text,
                                                                  JournalEntryResponseForInterest text,
                                                                  JournalEntryResponseForPenalty text,
                                                                  LoanRepaymentJsonResponse text NOT NULL,
                                                                  IsPrincipalReconciled boolean NOT NULL,
                                                                  IsInterestReconciled boolean NOT NULL,
                                                                  IsPenaltyReconciled boolean NOT NULL,
                                                                  CreatedById uuid NOT NULL,
                                                                  CreatedBy text,
                                                                  DateCreated timestamp without time zone NOT NULL,
                                                                  LastModifiedById uuid,
                                                                  LastModifiedBy text,
                                                                  LastModifiedDate timestamp without time zone,
                                                                  TenantId text,
                                                                  DeletedDate timestamp without time zone,
                                                                  DeletedById uuid,
                                                                  DeleteBy text,
                                                                  InterestAmountCalculated numeric,
                                                                  InterestAmountCredited numeric,
                                                                  InterestAmountDebited numeric,
                                                                  PenaltyAmountCalculated numeric,
                                                                  PenaltyAmountCredited numeric,
                                                                  PenaltyAmountDebited numeric,
                                                                  PrincipalAmountCalculated numeric,
                                                                  PrincipalAmountCredited numeric,
                                                                  PrincipalAmountDebited numeric,
                                                                  InterestAccrualCalculated numeric DEFAULT 0.0 NOT NULL,
                                                                  InterestAccrualCredited numeric DEFAULT 0.0 NOT NULL,
                                                                  InterestAccrualDebited numeric DEFAULT 0.0 NOT NULL,
                                                                  IsInterestAccrualReconciled boolean DEFAULT false NOT NULL,
                                                                  JournalEntryResponseForInterestAccrual text
);
ALTER TABLE LoanReconciliationActivity OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanRepaymentActivity (
                                                             Id uuid NOT NULL,
                                                             Comment text NOT NULL,
                                                             Action text NOT NULL,
                                                             LoanId uuid NOT NULL,
                                                             CreatedById uuid,
                                                             CreatedBy text,
                                                             DateCreated timestamp without time zone,
                                                             LastModifiedById uuid,
                                                             LastModifiedBy text,
                                                             LastModifiedDate timestamp without time zone,
                                                             TenantId text,
                                                             DeletedDate timestamp without time zone,
                                                             DeletedById uuid,
                                                             DeleteBy text,
                                                             EMI numeric,
                                                             IsPrincipalRepaymentSuccessful boolean DEFAULT false NOT NULL,
                                                             Interest numeric,
                                                             OutstandingPrincipalAtTheBeginning numeric,
                                                             OutstandingPrincipalAtTheEnd numeric,
                                                             PrincipalComponent numeric,
                                                             IsPaymentCalculationCompleted boolean DEFAULT false NOT NULL,
                                                             InterestReferenceId text,
                                                             IsInterestRepaymentSuccessful boolean DEFAULT false NOT NULL,
                                                             IsPenaltyRepaymentSuccessful boolean,
                                                             PenaltyReferenceId text,
                                                             PrincipalReferenceId text,
                                                             PenaltyAmountPaid numeric
);
ALTER TABLE LoanRepaymentActivity OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LoanRepaymentSchedule (
                                                             Id uuid NOT NULL,
                                                             LoanId uuid,
                                                             ScheduleData json NOT NULL,
                                                             DeletedDate timestamp without time zone,
                                                             DeletedById uuid,
                                                             DeleteBy character varying(100),
    CreatedById uuid NOT NULL,
    CreatedBy character varying(50) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(50),
    LastModifiedDate timestamp without time zone,
    TenantId character varying(50) NOT NULL
    );
ALTER TABLE LoanRepaymentSchedule OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS LookUpInfo (
                                                  Id uuid NOT NULL,
                                                  Name character varying(50) NOT NULL,
    Type character varying(255)
    );
ALTER TABLE LookUpInfo OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS OtherEligibilityReq (
                                                           Id uuid NOT NULL,
                                                           Title character varying(200) NOT NULL,
    Status character varying(50),
    Description character varying(250),
    AcceptedFormat text,
    IsDocRequired boolean DEFAULT false NOT NULL,
    PeriodValue integer NOT NULL,
    Period character varying(50),
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200)
    );
ALTER TABLE OtherEligibilityReq OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS PricingConfiguration (
                                                            Id uuid NOT NULL,
                                                            IntCalcMethod character varying(50) NOT NULL,
    IntComputeDays character varying(100),
    IntRateConfigBand json,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200),
    ProductId uuid NOT NULL
    );
ALTER TABLE PricingConfiguration OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS Product (
                                               Id uuid NOT NULL,
                                               Name character varying(50) NOT NULL,
    Description character varying(255),
    Code character varying(15),
    Type character varying(50),
    TypeId uuid,
    Category character varying(100),
    CategoryId uuid,
    SubCategory character varying(100),
    SubCategoryId uuid,
    Currency character varying(10) NOT NULL,
    CurrencyId uuid NOT NULL,
    MaxLoanTenure integer NOT NULL,
    MaxLoanTenurePeriod character varying(50) NOT NULL,
    MinLoanTenure integer NOT NULL,
    MinLoanTenurePeriod character varying(50) NOT NULL,
    MinLoanPrincipal numeric(18,4) DEFAULT 0.0 NOT NULL,
    MaxLoanPrincipal numeric(18,4) DEFAULT 0.0 NOT NULL,
    MinInterestRate integer DEFAULT 0 NOT NULL,
    MaxInterestRate integer DEFAULT 0 NOT NULL,
    AllowMultipleReq boolean DEFAULT false NOT NULL,
    IsDraft boolean DEFAULT false NOT NULL,
    Status character varying(50),
    RequestStatus text,
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200),
    CurrentStep integer NOT NULL,
    CustomerCategory character varying(50),
    IsNotificationEnabled boolean DEFAULT false NOT NULL,
    OldData text,
    SupportingDocument text
    );
ALTER TABLE Product OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS ProductActivity (
                                                       Id uuid NOT NULL,
                                                       Comment text,
                                                       Action text,
                                                       CreatedById uuid NOT NULL,
                                                       CreatedBy text,
                                                       DateCreated timestamp without time zone NOT NULL,
                                                       LastModifiedById uuid,
                                                       LastModifiedBy text,
                                                       LastModifiedDate timestamp without time zone,
                                                       ApprovedBy text,
                                                       ApprovedById uuid,
                                                       ApprovedDate timestamp without time zone,
                                                       TenantId text,
                                                       DeletedDate timestamp without time zone,
                                                       DeletedById uuid,
                                                       DeleteBy text,
                                                       ProductId uuid
);
ALTER TABLE ProductActivity OWNER TO loanmanagementdb;

CREATE TABLE IF NOT EXISTS ProductEligibilityCriteria (
                                                                  Id uuid NOT NULL,
                                                                  Status character varying(50),
    EarnType character varying(50),
    EarnValue numeric(18,4),
    EarnPeriodValue integer NOT NULL,
    EarnPeriod character varying(50),
    RequireEarning boolean DEFAULT false NOT NULL,
    RequireEquityContrib boolean DEFAULT false NOT NULL,
    EquityContribType character varying(50),
    ContributionValueFrom numeric(18,4) NOT NULL,
    ContributionValueTo numeric(18,4) NOT NULL,
    RequireSecurity boolean DEFAULT false NOT NULL,
    RequireOtherEligibilityCriteria boolean DEFAULT false NOT NULL,
    HasEligibility boolean DEFAULT false NOT NULL,
    IsDraft boolean DEFAULT false NOT NULL,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200),
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    ProductId uuid NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    TenantId character varying(50)
    );ALTER TABLE ProductEligibilityCriteria OWNER TO loanmanagementdb;

--
-- Name: SecurityDocument; Type: TABLE; Schema: seabaas; Owner: loanmanagementdb
--

CREATE TABLE IF NOT EXISTS SecurityDocument (
                                                        Id uuid NOT NULL,
                                                        Name character varying(200) NOT NULL,
    Status character varying(50) NOT NULL,
    Type character varying(100),
    CreatedById uuid NOT NULL,
    CreatedBy character varying(200) NOT NULL,
    DateCreated timestamp without time zone NOT NULL,
    LastModifiedById uuid,
    LastModifiedBy character varying(200),
    LastModifiedDate timestamp without time zone,
    ApprovedBy character varying(200),
    ApprovedById uuid,
    ApprovedDate timestamp without time zone,
    TenantId text,
    DeletedDate timestamp without time zone,
    DeletedById uuid,
    DeleteBy character varying(200)
    );ALTER TABLE SecurityDocument OWNER TO loanmanagementdb;

--
-- Name: __EFMigrationsHistory; Type: TABLE; Schema: seabaas; Owner: loanmanagementdb
--
CREATE TABLE IF NOT EXISTS __EFMigrationsHistory (
    MigrationId character varying(150) NOT NULL,
    ProductVersion character varying(32) NOT NULL
    );ALTER TABLE __EFMigrationsHistory OWNER TO loanmanagementdb;

-- Name: AccountingEntry PK_AccountingEntry; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY AccountingEntry
    ADD CONSTRAINT PK_AccountingEntry PRIMARY KEY (Id);

-- Name: ChargeAndTax PK_ChargeAndTax; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ChargeAndTax
    ADD CONSTRAINT PK_ChargeAndTax PRIMARY KEY (Id);

-- Name: ChargesTaxesPenalty PK_ChargesTaxesPenalty; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ChargesTaxesPenalty
    ADD CONSTRAINT PK_ChargesTaxesPenalty PRIMARY KEY (Id);

-- Name: DisburseLoanDetails PK_DisburseLoanDetails; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY DisburseLoanDetails
    ADD CONSTRAINT PK_DisburseLoanDetails PRIMARY KEY (Id);

-- Name: EligibilityCriteriaSecurityDoc PK_EligibilityCriteriaSecurityDoc; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY EligibilityCriteriaSecurityDoc
    ADD CONSTRAINT PK_EligibilityCriteriaSecurityDoc PRIMARY KEY (Id);

-- Name: InterestAccrualActivity PK_InterestAccrualActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY InterestAccrualActivity
    ADD CONSTRAINT PK_InterestAccrualActivity PRIMARY KEY (Id);

-- Name: Loan PK_Loan; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY Loan
    ADD CONSTRAINT PK_Loan PRIMARY KEY (Id);

-- Name: LoanActivity PK_LoanActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanActivity
    ADD CONSTRAINT PK_LoanActivity PRIMARY KEY (Id);

-- Name: LoanAsset PK_LoanAsset; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanAsset
    ADD CONSTRAINT PK_LoanAsset PRIMARY KEY (Id);

-- Name: LoanDefaulters PK_LoanDefaulters; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanDefaulters
    ADD CONSTRAINT PK_LoanDefaulters PRIMARY KEY (Id);

-- Name: LoanReconciliationActivity PK_LoanReconciliationActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanReconciliationActivity
    ADD CONSTRAINT PK_LoanReconciliationActivity PRIMARY KEY (Id);

-- Name: LoanRepaymentActivity PK_LoanRepaymentActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanRepaymentActivity
    ADD CONSTRAINT PK_LoanRepaymentActivity PRIMARY KEY (Id);

-- Name: LoanRepaymentSchedule PK_LoanRepaymentSchedule; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanRepaymentSchedule
    ADD CONSTRAINT PK_LoanRepaymentSchedule PRIMARY KEY (Id);

-- Name: LookUpInfo PK_LookUpInfo; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LookUpInfo
    ADD CONSTRAINT PK_LookUpInfo PRIMARY KEY (Id);

-- Name: OtherEligibilityReq PK_OtherEligibilityReq; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY OtherEligibilityReq
    ADD CONSTRAINT PK_OtherEligibilityReq PRIMARY KEY (Id);

-- Name: PricingConfiguration PK_PricingConfiguration; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY PricingConfiguration
    ADD CONSTRAINT PK_PricingConfiguration PRIMARY KEY (Id);

-- Name: Product PK_Product; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY Product
    ADD CONSTRAINT PK_Product PRIMARY KEY (Id);

-- Name: ProductActivity PK_ProductActivity; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ProductActivity
    ADD CONSTRAINT PK_ProductActivity PRIMARY KEY (Id);

-- Name: ProductEligibilityCriteria PK_ProductEligibilityCriteria; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ProductEligibilityCriteria
    ADD CONSTRAINT PK_ProductEligibilityCriteria PRIMARY KEY (Id);

-- Name: SecurityDocument PK_SecurityDocument; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY SecurityDocument
    ADD CONSTRAINT PK_SecurityDocument PRIMARY KEY (Id);

-- Name: __EFMigrationsHistory PK___EFMigrationsHistory; Type: CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY __EFMigrationsHistory
    ADD CONSTRAINT PK___EFMigrationsHistory PRIMARY KEY (MigrationId);

-- Name: IX_AccountingEntry_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_AccountingEntry_ProductId ON AccountingEntry USING btree (ProductId);

-- Name: IX_ChargeAndTax_ChargeTaxPenaltyId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_ChargeAndTax_ChargeTaxPenaltyId ON ChargeAndTax USING btree (ChargeTaxPenaltyId);

-- Name: IX_ChargesTaxesPenalty_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_ChargesTaxesPenalty_ProductId ON ChargesTaxesPenalty USING btree (ProductId);
-- TOC entry 4345 (class 1259 OID 94400)
-- Name: IX_DisburseLoanDetails_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
--

CREATE INDEX IX_DisburseLoanDetails_LoanId ON DisburseLoanDetails USING btree (LoanId);

-- Name: IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_EligibilityCriteriaSecurityDoc_OtherEligibilityReqId ON EligibilityCriteriaSecurityDoc USING btree (OtherEligibilityReqId);

-- Name: IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteriaId ON EligibilityCriteriaSecurityDoc USING btree (ProductEligibilityCriteriaId);

-- Name: IX_EligibilityCriteriaSecurityDoc_SecurityDocId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_EligibilityCriteriaSecurityDoc_SecurityDocId ON EligibilityCriteriaSecurityDoc USING btree (SecurityDocId);

-- Name: IX_InterestAccrualActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_InterestAccrualActivity_LoanId ON InterestAccrualActivity USING btree (LoanId);

-- Name: IX_LoanActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_LoanActivity_LoanId ON LoanActivity USING btree (LoanId);

-- Name: IX_LoanAsset_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_LoanAsset_LoanId ON LoanAsset USING btree (LoanId);

-- Name: IX_LoanDefaulters_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE UNIQUE INDEX IX_LoanDefaulters_LoanId ON LoanDefaulters USING btree (LoanId);

-- Name: IX_LoanReconciliationActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_LoanReconciliationActivity_LoanId ON LoanReconciliationActivity USING btree (LoanId);

-- Name: IX_LoanRepaymentActivity_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_LoanRepaymentActivity_LoanId ON LoanRepaymentActivity USING btree (LoanId);

-- Name: IX_LoanRepaymentSchedule_LoanId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_LoanRepaymentSchedule_LoanId ON LoanRepaymentSchedule USING btree (LoanId);

-- Name: IX_Loan_LoanAccount; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE UNIQUE INDEX IX_Loan_LoanAccount ON Loan USING btree (LoanAccount);

-- Name: IX_Loan_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_Loan_ProductId ON Loan USING btree (ProductId);

-- Name: IX_PricingConfiguration_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_PricingConfiguration_ProductId ON PricingConfiguration USING btree (ProductId);

-- Name: IX_ProductActivity_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_ProductActivity_ProductId ON ProductActivity USING btree (ProductId);

-- Name: IX_ProductEligibilityCriteria_ProductId; Type: INDEX; Schema: seabaas; Owner: loanmanagementdb
CREATE INDEX IX_ProductEligibilityCriteria_ProductId ON ProductEligibilityCriteria USING btree (ProductId);

-- Name: AccountingEntry FK_AccountingEntry_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY AccountingEntry
    ADD CONSTRAINT FK_AccountingEntry_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id) ON DELETE CASCADE;

-- Name: ChargeAndTax FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ChargeAndTax
    ADD CONSTRAINT FK_ChargeAndTax_ChargesTaxesPenalty_ChargeTaxPenaltyId FOREIGN KEY (ChargeTaxPenaltyId) REFERENCES ChargesTaxesPenalty(Id) ON DELETE CASCADE;

-- Name: ChargesTaxesPenalty FK_ChargesTaxesPenalty_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ChargesTaxesPenalty
    ADD CONSTRAINT FK_ChargesTaxesPenalty_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id) ON DELETE CASCADE;

-- Name: DisburseLoanDetails FK_DisburseLoanDetails_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY DisburseLoanDetails
    ADD CONSTRAINT FK_DisburseLoanDetails_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY EligibilityCriteriaSecurityDoc
    ADD CONSTRAINT FK_EligibilityCriteriaSecurityDoc_OtherEligibilityReq_OtherEli FOREIGN KEY (OtherEligibilityReqId) REFERENCES OtherEligibilityReq(Id) ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY EligibilityCriteriaSecurityDoc
    ADD CONSTRAINT FK_EligibilityCriteriaSecurityDoc_ProductEligibilityCriteria_P FOREIGN KEY (ProductEligibilityCriteriaId) REFERENCES ProductEligibilityCriteria(Id) ON DELETE CASCADE;

-- Name: EligibilityCriteriaSecurityDoc FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY EligibilityCriteriaSecurityDoc
    ADD CONSTRAINT FK_EligibilityCriteriaSecurityDoc_SecurityDocument_SecurityDoc FOREIGN KEY (SecurityDocId) REFERENCES SecurityDocument(Id) ON DELETE CASCADE;

-- Name: InterestAccrualActivity FK_InterestAccrualActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY InterestAccrualActivity
    ADD CONSTRAINT FK_InterestAccrualActivity_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanActivity FK_LoanActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanActivity
    ADD CONSTRAINT FK_LoanActivity_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanAsset FK_LoanAsset_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanAsset
    ADD CONSTRAINT FK_LoanAsset_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanDefaulters FK_LoanDefaulters_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanDefaulters
    ADD CONSTRAINT FK_LoanDefaulters_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanReconciliationActivity FK_LoanReconciliationActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanReconciliationActivity
    ADD CONSTRAINT FK_LoanReconciliationActivity_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanRepaymentActivity FK_LoanRepaymentActivity_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanRepaymentActivity
    ADD CONSTRAINT FK_LoanRepaymentActivity_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: LoanRepaymentSchedule FK_LoanRepaymentSchedule_Loan_LoanId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY LoanRepaymentSchedule
    ADD CONSTRAINT FK_LoanRepaymentSchedule_Loan_LoanId FOREIGN KEY (LoanId) REFERENCES Loan(Id) ON DELETE CASCADE;

-- Name: Loan FK_Loan_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY Loan
    ADD CONSTRAINT FK_Loan_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id) ON DELETE CASCADE;

                                                                                                                      -- Name: PricingConfiguration FK_PricingConfiguration_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY PricingConfiguration
    ADD CONSTRAINT FK_PricingConfiguration_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id) ON DELETE CASCADE;

                                                                                                                                      -- Name: ProductActivity FK_ProductActivity_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ProductActivity
    ADD CONSTRAINT FK_ProductActivity_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id);

-- Name: ProductEligibilityCriteria FK_ProductEligibilityCriteria_Product_ProductId; Type: FK CONSTRAINT; Schema: seabaas; Owner: loanmanagementdb
ALTER TABLE ONLY ProductEligibilityCriteria
    ADD CONSTRAINT FK_ProductEligibilityCriteria_Product_ProductId FOREIGN KEY (ProductId) REFERENCES Product(Id) ON DELETE CASCADE;

-- Name: TABLE AccountingEntry; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE AccountingEntry TO loanmanagementdb;

-- Name: TABLE ChargeAndTax; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE ChargeAndTax TO loanmanagementdb;

-- Name: TABLE ChargesTaxesPenalty; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE ChargesTaxesPenalty TO loanmanagementdb;

-- Name: TABLE DisburseLoanDetails; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE DisburseLoanDetails TO loanmanagementdb;

-- Name: TABLE EligibilityCriteriaSecurityDoc; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE EligibilityCriteriaSecurityDoc TO loanmanagementdb;

-- Name: TABLE InterestAccrualActivity; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE InterestAccrualActivity TO loanmanagementdb;

-- Name: TABLE Loan; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE Loan TO loanmanagementdb;

-- Name: TABLE LoanActivity; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanActivity TO loanmanagementdb;

-- Name: TABLE LoanAsset; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanAsset TO loanmanagementdb;

-- Name: TABLE LoanDefaulters; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanDefaulters TO loanmanagementdb;

-- Name: TABLE LoanReconciliationActivity; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanReconciliationActivity TO loanmanagementdb;

-- Name: TABLE LoanRepaymentActivity; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanRepaymentActivity TO loanmanagementdb;

-- Name: TABLE LoanRepaymentSchedule; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LoanRepaymentSchedule TO loanmanagementdb;

-- Name: TABLE LookUpInfo; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE LookUpInfo TO loanmanagementdb;

-- Name: TABLE OtherEligibilityReq; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE OtherEligibilityReq TO loanmanagementdb;

-- Name: TABLE PricingConfiguration; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE PricingConfiguration TO loanmanagementdb;

-- Name: TABLE Product; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE Product TO loanmanagementdb;

-- Name: TABLE ProductActivity; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE ProductActivity TO loanmanagementdb;

-- Name: TABLE ProductEligibilityCriteria; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE ProductEligibilityCriteria TO loanmanagementdb;

-- Name: TABLE SecurityDocument; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE SecurityDocument TO loanmanagementdb;

-- Name: TABLE __EFMigrationsHistory; Type: ACL; Schema: seabaas; Owner: loanmanagementdb
GRANT SELECT,REFERENCES,TRIGGER ON TABLE __EFMigrationsHistory TO loanmanagementdb;
