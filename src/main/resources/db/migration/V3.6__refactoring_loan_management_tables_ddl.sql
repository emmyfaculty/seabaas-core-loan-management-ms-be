DROP TABLE IF EXISTS eligibility_criteria_security_doc CASCADE;
DROP TABLE IF EXISTS system_events_audit CASCADE;
DROP TABLE IF EXISTS installment_frequency CASCADE;
DROP TABLE IF EXISTS disbursement_method CASCADE;
DROP TABLE IF EXISTS disbursement_account_source CASCADE;
DROP TABLE IF EXISTS interest_accrual_options CASCADE;
DROP TABLE IF EXISTS eod_record CASCADE;
DROP TABLE IF EXISTS interest_transaction CASCADE;
DROP TABLE IF EXISTS loan_actors CASCADE;
DROP TABLE IF EXISTS loan_liquidation CASCADE;
DROP TABLE IF EXISTS temp_loan CASCADE;
DROP TABLE IF EXISTS loan_restructuring CASCADE;
DROP TABLE IF EXISTS overdraft_contract CASCADE;
DROP TABLE IF EXISTS overdraft_session CASCADE;
DROP TABLE IF EXISTS overdraft_transaction CASCADE;
DROP TABLE IF EXISTS loan_management_request CASCADE;
DROP TABLE IF EXISTS charge_and_tax CASCADE;
DROP TABLE IF EXISTS equity_contribution CASCADE;
DROP TABLE IF EXISTS loan_disbursements CASCADE;
DROP TABLE IF EXISTS loan_repayment_activity CASCADE;
DROP TABLE IF EXISTS loan_repayment_schedule CASCADE;
DROP TABLE IF EXISTS loan_reconciliation_activity CASCADE;
DROP TABLE IF EXISTS loan_defaulters CASCADE;
DROP TABLE IF EXISTS loan_asset CASCADE;
DROP TABLE IF EXISTS loan_activity CASCADE;
DROP TABLE IF EXISTS interest_accrual_activity CASCADE;
DROP TABLE IF EXISTS loan CASCADE;
DROP TABLE IF EXISTS charges_taxes_penalty CASCADE;
DROP TABLE IF EXISTS accounting_entry CASCADE;
DROP TABLE IF EXISTS look_up_info CASCADE;
DROP TABLE IF EXISTS other_eligibility_req CASCADE;
DROP TABLE IF EXISTS cm_loan_interest_rate_changes CASCADE;


CREATE TABLE IF NOT EXISTS lm_loan_disbursements (
                                       lm_id UUID PRIMARY KEY,
                                       lm_percentage INTEGER NOT NULL,
                                       lm_disburse_method VARCHAR(255) NOT NULL,
                                       lm_amount NUMERIC(19, 4) NOT NULL,
                                       lm_tranch_id INTEGER NOT NULL,
                                       lm_scheduled_disbursement_date TIMESTAMP,
                                       lm_disbursed_date TIMESTAMP,
                                       lm_status VARCHAR(255) NOT NULL,
                                       lm_created_by_id UUID NOT NULL,
                                       lm_created_by VARCHAR(255) NOT NULL,
                                       lm_date_created TIMESTAMP NOT NULL,
                                       lm_last_modified_by_id UUID,
                                       lm_last_modified_by VARCHAR(255),
                                       lm_last_modified_date TIMESTAMP,
                                       lm_deleted_date TIMESTAMP,
                                       lm_deleted_by_id UUID,
                                       lm_delete_by VARCHAR(255),
                                       lm_journal_request_body JSONB,
                                       lm_journal_response_body JSONB,
                                       lm_transaction_reversal_body JSONB,
                                       lm_is_transaction_reversed BOOLEAN DEFAULT false,
                                       lm_is_disbursed BOOLEAN DEFAULT false,
                                       lm_request_id UUID,
                                       lm_loan_id UUID
);

-- Indexes
CREATE INDEX idx_lm_loan_disbursements_lm_created_by_id ON lm_loan_disbursements (lm_created_by_id);
CREATE INDEX idx_lm_loan_disbursements_lm_last_modified_by_id ON lm_loan_disbursements (lm_last_modified_by_id);
CREATE INDEX idx_lm_loan_disbursements_lm_deleted_by_id ON lm_loan_disbursements (lm_deleted_by_id);
CREATE INDEX idx_lm_loan_disbursements_lm_request_id ON lm_loan_disbursements (lm_request_id);
CREATE INDEX idx_lm_loan_disbursements_lm_loan_id ON lm_loan_disbursements (lm_loan_id);


CREATE TABLE IF NOT EXISTS lm_charge_and_tax (
                                   lm_id UUID PRIMARY KEY,
                                   lm_charge_type VARCHAR(255),
                                   lm_charge DOUBLE PRECISION NOT NULL,
                                   lm_unit VARCHAR(255),
                                   lm_apply VARCHAR(255),
                                   lm_initiate_charge_deduction BOOLEAN NOT NULL,
                                   lm_charge_amount_type VARCHAR(255),
                                   lm_initiate_charge_after INT NOT NULL,
                                   lm_percent_charge VARCHAR(255),
                                   lm_deduction_pattern VARCHAR(255),
                                   lm_period VARCHAR(255),
                                   lm_period_num INT NOT NULL,
                                   lm_posting_frequency VARCHAR(255),
                                   lm_name VARCHAR(255),
                                   lm_description VARCHAR(255),
                                   lm_code VARCHAR(255),
                                   lm_type VARCHAR(255),
                                   lm_ledger TEXT,
                                   lm_created_by_id UUID NOT NULL,
                                   lm_created_by VARCHAR(255) NOT NULL,
                                   lm_date_created TIMESTAMP NOT NULL,
                                   lm_last_modified_by_id UUID,
                                   lm_last_modified_by VARCHAR(255),
                                   lm_last_modified_date TIMESTAMP,
                                   lm_is_journal_posted BOOLEAN DEFAULT FALSE,
                                   lm_is_transaction_reversed BOOLEAN DEFAULT FALSE,
                                   lm_transaction_response_body TEXT,
                                   lm_charge_tax_request_json JSONB,
                                   lm_charge_tax_response_json JSONB,
                                   lm_tenant_id VARCHAR(255),
                                   lm_deleted_date TIMESTAMP,
                                   lm_deleted_by_id UUID,
                                   lm_delete_by VARCHAR(255),
                                   disbursement_id UUID REFERENCES lm_loan_disbursements(lm_id),
                                   lm_loan_id UUID
);

-- Indexes
CREATE INDEX idx_lm_charge_and_tax_lm_created_by_id ON lm_charge_and_tax (lm_created_by_id);
CREATE INDEX idx_lm_charge_and_tax_lm_last_modified_by_id ON lm_charge_and_tax (lm_last_modified_by_id);
CREATE INDEX idx_lm_charge_and_tax_disbursement_id ON lm_charge_and_tax (disbursement_id);
CREATE INDEX idx_lm_charge_and_tax_lm_loan_id ON lm_charge_and_tax (lm_loan_id);



CREATE TABLE IF NOT EXISTS lm_disbursement_method (
                                        lm_id UUID PRIMARY KEY,
                                        lm_disbursement_name VARCHAR(20) NOT NULL UNIQUE,
                                        lm_created_by VARCHAR(200) NOT NULL,
                                        lm_is_disbursement_date_required INT,
                                        lm_date_created TIMESTAMP NOT NULL,
                                        lm_last_modified_by_id UUID,
                                        lm_last_modified_by VARCHAR(200),
                                        lm_last_modified_date TIMESTAMP,
                                        CONSTRAINT chk_lm_disbursement_method_is_disbursement_date_required CHECK (lm_is_disbursement_date_required IN (0, 1))
);

-- Indexes
CREATE INDEX idx_lm_disbursement_method_lm_created_by ON lm_disbursement_method (lm_created_by);
CREATE INDEX idx_lm_disbursement_method_lm_last_modified_by_id ON lm_disbursement_method (lm_last_modified_by_id);


CREATE TABLE IF NOT EXISTS lm_equity_contribution (
                                        lm_id UUID PRIMARY KEY,
                                        lm_created_by_id UUID,
                                        lm_created_by VARCHAR(255) NOT NULL,
                                        lm_date_created TIMESTAMP NOT NULL,
                                        lm_last_modified_by_id UUID,
                                        lm_last_modified_by VARCHAR(255),
                                        lm_last_modified_date TIMESTAMP,
                                        lm_deleted_date TIMESTAMP,
                                        lm_deleted_by_id UUID,
                                        lm_delete_by VARCHAR(255),
                                        lm_journal_request_body JSONB,
                                        lm_journal_response_body JSONB,
                                        lm_transaction_reversal_body JSONB,
                                        lm_is_transaction_reversed BOOLEAN DEFAULT FALSE,
                                        lm_is_transaction_success BOOLEAN DEFAULT FALSE,
                                        lm_request_id UUID,
                                        lm_loan_id UUID
);

-- Indexes
CREATE INDEX idx_lm_equity_contribution_lm_created_by_id ON lm_equity_contribution (lm_created_by_id);
CREATE INDEX idx_lm_equity_contribution_lm_request_id ON lm_equity_contribution (lm_request_id);
CREATE INDEX idx_lm_equity_contribution_lm_loan_id ON lm_equity_contribution (lm_loan_id);


CREATE TABLE IF NOT EXISTS lm_loan_activity (
                                  lm_id UUID PRIMARY KEY,
                                  lm_comment_text TEXT,
                                  lm_action VARCHAR(255),
                                  lm_created_by_id UUID NOT NULL,
                                  lm_created_by VARCHAR(255) NOT NULL,
                                  lm_date_created TIMESTAMP NOT NULL,
                                  lm_last_modified_by_id UUID,
                                  lm_last_modified_by VARCHAR(255),
                                  lm_last_modified_date TIMESTAMP,
                                  lm_tenant_id VARCHAR(255),
                                  lm_loan_id UUID,
                                  lm_next_action VARCHAR(255)
);

-- Indexes
CREATE INDEX idx_lm_loan_activity_lm_created_by_id ON lm_loan_activity (lm_created_by_id);
CREATE INDEX idx_lm_loan_activity_lm_last_modified_by_id ON lm_loan_activity (lm_last_modified_by_id);
CREATE INDEX idx_lm_loan_activity_lm_loan_id ON lm_loan_activity (lm_loan_id);


CREATE TABLE IF NOT EXISTS lm_loan_asset (
                               lm_id UUID PRIMARY KEY,
                               lm_asset_id UUID NOT NULL,
                               lm_asset_name VARCHAR(255) NOT NULL,
                               lm_asset_value NUMERIC(19, 4) NOT NULL,
                               lm_address VARCHAR(255),
                               lm_file_name VARCHAR(255),
                               lm_file_url VARCHAR(255) NOT NULL,
                               lm_request_id UUID,
                               lm_loan_id UUID,
                               lm_document_content TEXT,
                               lm_collateral_id UUID,
                               lm_collateral_type VARCHAR(255)
);

-- Indexes
CREATE INDEX idx_lm_loan_asset_lm_asset_id ON lm_loan_asset (lm_asset_id);
CREATE INDEX idx_lm_loan_asset_lm_request_id ON lm_loan_asset (lm_request_id);
CREATE INDEX idx_lm_loan_asset_lm_loan_id ON lm_loan_asset (lm_loan_id);
CREATE INDEX idx_lm_loan_asset_lm_collateral_id ON lm_loan_asset (lm_collateral_id);


CREATE TABLE IF NOT EXISTS lm_loan_liquidation (
                                     lm_id UUID PRIMARY KEY,
                                     lm_liquidation_event VARCHAR(255),
                                     lm_loan_id UUID NOT NULL,
                                     lm_loan_request_id UUID NOT NULL,
                                     lm_principal NUMERIC(19, 4),
                                     lm_accrued_interest NUMERIC(19, 4),
                                     lm_accrued_fee NUMERIC(19, 4),
                                     lm_accrued_penalty NUMERIC(19, 4),
                                     lm_total_paid_fees NUMERIC(19, 4),
                                     lm_total_paid_interest NUMERIC(19, 4),
                                     lm_total_paid_principal NUMERIC(19, 4),
                                     lm_total_paid_penalty NUMERIC(19, 4),
                                     lm_total_outstanding_loan_amount NUMERIC(19, 4),
                                     lm_outstanding_principal NUMERIC(19, 4),
                                     lm_prepayment_amount NUMERIC(19, 4),
                                     lm_liquidation_status VARCHAR(255),
                                     lm_created_by VARCHAR(255),
                                     lm_created_by_user_id UUID,
                                     lm_reviewed_by VARCHAR(255),
                                     lm_reviewed_by_user_id UUID,
                                     lm_date_created TIMESTAMP,
                                     lm_date_reviewed TIMESTAMP,
                                     lm_notify_customer BOOLEAN,
                                     lm_reason TEXT
);

-- Indexes
CREATE INDEX idx_lm_loan_liquidation_lm_loan_id ON lm_loan_liquidation (lm_loan_id);
CREATE INDEX idx_lm_loan_liquidation_lm_loan_request_id ON lm_loan_liquidation (lm_loan_request_id);
CREATE INDEX idx_lm_loan_liquidation_lm_created_by_user_id ON lm_loan_liquidation (lm_created_by_user_id);
CREATE INDEX idx_lm_loan_liquidation_lm_reviewed_by_user_id ON lm_loan_liquidation (lm_reviewed_by_user_id);


CREATE TABLE IF NOT EXISTS lm_loan (
                         lm_id UUID PRIMARY KEY,
                         lm_customer_name VARCHAR(255) NOT NULL,
                         lm_customer_id VARCHAR(255) NOT NULL,
                         lm_acct_no VARCHAR(255) NOT NULL,
                         lm_bvn VARCHAR(255) NOT NULL,
                         lm_turnover_earn_period VARCHAR(255),
                         lm_turnover_earning_type VARCHAR(255),
                         lm_turnover_duration INTEGER,
                         lm_earn_value NUMERIC(19, 4),
                         lm_product_purpose VARCHAR(255) NOT NULL,
                         lm_principal NUMERIC(19, 4) NOT NULL,
                         lm_disburse_amount NUMERIC(19, 4),
                         lm_interest_rate NUMERIC(19, 4),
                         lm_tenor_value INTEGER,
                         lm_tenor_period VARCHAR(255),
                         lm_is_moratorium_req BOOLEAN,
                         lm_moratorium_value INTEGER,
                         lm_moratorium_period VARCHAR(255),
                         lm_moratorium_duration VARCHAR(255),
                         lm_is_grace_req BOOLEAN,
                         lm_grace_value INTEGER,
                         lm_grace_period VARCHAR(255),
                         lm_disburse_method VARCHAR(255) NOT NULL,
                         lm_disburse_acct VARCHAR(255),
                         lm_disburse_date TIMESTAMP,
                         lm_moratorium_expiry_date TIMESTAMP,
                         lm_other_acct_no VARCHAR(255),
                         lm_is_disburse_not_req BOOLEAN,
                         lm_notification_channel VARCHAR(255),
                         lm_email VARCHAR(255),
                         lm_repayment_channel VARCHAR(255),
                         lm_repayment_source VARCHAR(255),
                         lm_repayment_acct VARCHAR(255),
                         lm_status VARCHAR(255) NOT NULL,
                         lm_tenant_id VARCHAR(255),
                         lm_created_by VARCHAR(255),
                         lm_created_by_id UUID,
                         lm_date_created TIMESTAMP,
                         lm_last_modified_by_id UUID,
                         lm_last_modified_by VARCHAR(255),
                         lm_last_modified_date TIMESTAMP,
                         lm_reviewed_by VARCHAR(255),
                         lm_reviewed_by_id UUID,
                         lm_reviewed_date TIMESTAMP,
                         lm_deleted_date TIMESTAMP,
                         lm_deleted_by_id UUID,
                         lm_delete_by VARCHAR(255),
                         lm_request_status VARCHAR(255),
                         lm_loan_request_type VARCHAR(255),
                         lm_equity_contribution BIGINT,
                         lm_is_equity_req BOOLEAN,
                         lm_repayment_frequency VARCHAR(255),
                         lm_repayment_pattern VARCHAR(255),
                         lm_disbursement_account_ledger_id VARCHAR(255),
                         lm_customer_category VARCHAR(255) NOT NULL,
                         lm_loan_account VARCHAR(255),
                         lm_is_notification_enabled BOOLEAN,
                         lm_supporting_document VARCHAR(255),
                         lm_currency VARCHAR(255),
                         lm_channel VARCHAR(255),
                         lm_application_stage VARCHAR(255),
                         lm_disbursement_account_source VARCHAR(255),
                         lm_interest_accrual_option VARCHAR(255),
                         lm_product_id UUID,
                         lm_product_type UUID,
                         lm_initiator_branch VARCHAR(255),
                         lm_reviewer_branch VARCHAR(255),
                         lm_reviewer VARCHAR(255),
                         lm_reviewer_comment VARCHAR(255),
                         lm_product_name VARCHAR(255),
                         lm_is_draft BOOLEAN,
                         lm_is_request BOOLEAN,
                         lm_is_record BOOLEAN,
                         lm_relationship_officer VARCHAR(255),
                         lm_relationship_officer_name VARCHAR(255),
                         lm_is_super_user BOOLEAN,
                         lm_is_staff BOOLEAN,
                         lm_disbursed VARCHAR(255),
                         lm_custom_start_date TIMESTAMP,
                         lm_custom_tenor VARCHAR(255),
                         lm_custom_tenor_duration VARCHAR(255),
                         lm_loan_type_name VARCHAR(255),
                         lm_loan_type_id UUID,
                         lm_is_tranches_enabled BOOLEAN,
                         lm_interest_value_effective_date VARCHAR(255),
                         lm_interest_value_scheduled_date TIMESTAMP,
                         lm_changed_columns VARCHAR(255),
                         lm_account_id VARCHAR(255),
                         lm_maturity_date TIMESTAMP,
                         lm_customer_branch VARCHAR(255)
);

-- Indexes
CREATE INDEX idx_lm_loan_lm_customer_id ON lm_loan (lm_customer_id);
CREATE INDEX idx_lm_loan_lm_status ON lm_loan (lm_status);
CREATE INDEX idx_lm_loan_lm_loan_request_type ON lm_loan (lm_loan_request_type);
CREATE INDEX idx_lm_loan_lm_tenant_id ON lm_loan (lm_tenant_id);
CREATE INDEX idx_lm_loan_lm_product_id ON lm_loan (lm_product_id);
CREATE INDEX idx_lm_loan_lm_product_type ON lm_loan (lm_product_type);
CREATE INDEX idx_lm_loan_lm_loan_type_id ON lm_loan (lm_loan_type_id);
CREATE INDEX idx_lm_loan_lm_reviewed_by_id ON lm_loan (lm_reviewed_by_id);
CREATE INDEX idx_lm_loan_lm_created_by_id ON lm_loan (lm_created_by_id);
CREATE INDEX idx_lm_loan_lm_last_modified_by_id ON lm_loan (lm_last_modified_by_id);
CREATE INDEX idx_lm_loan_lm_deleted_by_id ON lm_loan (lm_deleted_by_id);
CREATE INDEX idx_lm_loan_lm_reviewed_date ON lm_loan (lm_reviewed_date);
CREATE INDEX idx_lm_loan_lm_date_created ON lm_loan (lm_date_created);
CREATE INDEX idx_lm_loan_lm_last_modified_date ON lm_loan (lm_last_modified_date);



CREATE TABLE IF NOT EXISTS lm_loan_repayment_schedule (
                                            lm_id UUID PRIMARY KEY,
                                            lm_due_date TIMESTAMP NOT NULL,
                                            lm_grace_period TIMESTAMP,
                                            lm_total_amount DOUBLE PRECISION NOT NULL,
                                            lm_principal DOUBLE PRECISION NOT NULL,
                                            lm_interest DOUBLE PRECISION NOT NULL,
                                            lm_fees DOUBLE PRECISION,
                                            lm_penalty DOUBLE PRECISION,
                                            lm_total_amount_paid DOUBLE PRECISION,
                                            lm_principal_paid DOUBLE PRECISION,
                                            lm_interest_accrued DOUBLE PRECISION,
                                            lm_fees_accrued DOUBLE PRECISION,
                                            lm_penalty_accrued DOUBLE PRECISION,
                                            lm_interest_paid DOUBLE PRECISION,
                                            lm_fees_paid DOUBLE PRECISION,
                                            lm_taxes DOUBLE PRECISION,
                                            lm_taxes_paid DOUBLE PRECISION,
                                            lm_penalty_paid DOUBLE PRECISION,
                                            lm_payment_status VARCHAR(255) NOT NULL,
                                            lm_deleted_date TIMESTAMP,
                                            lm_deleted_by_id UUID,
                                            lm_delete_by VARCHAR(255),
                                            lm_created_by_id UUID NOT NULL,
                                            lm_created_by VARCHAR(255) NOT NULL,
                                            lm_date_created TIMESTAMP NOT NULL,
                                            lm_last_modified_by_id UUID,
                                            lm_last_modified_by VARCHAR(255),
                                            lm_last_modified_date TIMESTAMP,
                                            lm_tenant_id VARCHAR(255),
                                            lm_loan_id UUID
);

-- Indexes
CREATE INDEX idx_lm_loan_repayment_schedule_lm_due_date ON lm_loan_repayment_schedule (lm_due_date);
CREATE INDEX idx_lm_loan_repayment_schedule_lm_payment_status ON lm_loan_repayment_schedule (lm_payment_status);
CREATE INDEX idx_lm_loan_repayment_schedule_lm_created_by_id ON lm_loan_repayment_schedule (lm_created_by_id);
CREATE INDEX idx_lm_loan_repayment_schedule_lm_loan_id ON lm_loan_repayment_schedule (lm_loan_id);


CREATE TABLE IF NOT EXISTS lm_loan_management_request (
                                            lm_id UUID PRIMARY KEY,
                                            lm_customer_name VARCHAR(255) NOT NULL,
                                            lm_customer_id VARCHAR(255) NOT NULL,
                                            lm_acct_no VARCHAR(255) NOT NULL,
                                            lm_bvn VARCHAR(255) NOT NULL,
                                            lm_turnover_earn_period VARCHAR(255),
                                            lm_turnover_earning_type VARCHAR(255),
                                            lm_turnover_duration INTEGER,
                                            lm_earn_value NUMERIC,
                                            lm_product_purpose VARCHAR(255) NOT NULL,
                                            lm_principal NUMERIC NOT NULL,
                                            lm_disburse_amount NUMERIC,
                                            lm_interest_rate NUMERIC,
                                            lm_tenor_value INTEGER,
                                            lm_tenor_period VARCHAR(255),
                                            lm_is_moratorium_req BOOLEAN,
                                            lm_moratorium_value INTEGER,
                                            lm_moratorium_period VARCHAR(255),
                                            lm_moratorium_duration VARCHAR(255),
                                            lm_is_grace_req BOOLEAN,
                                            lm_grace_value INTEGER,
                                            lm_grace_period VARCHAR(255),
                                            lm_disburse_method VARCHAR(255) NOT NULL,
                                            lm_disburse_acct VARCHAR(255),
                                            lm_disburse_date TIMESTAMP,
                                            lm_other_acct_no VARCHAR(255),
                                            lm_is_disburse_not_req BOOLEAN,
                                            lm_notification_channel VARCHAR(255),
                                            lm_email VARCHAR(255),
                                            lm_repayment_channel VARCHAR(255),
                                            lm_repayment_source VARCHAR(255),
                                            lm_repayment_acct VARCHAR(255),
                                            lm_status VARCHAR(255) NOT NULL,
                                            lm_tenant_id VARCHAR(255),
                                            lm_created_by VARCHAR(255),
                                            lm_created_by_id UUID,
                                            lm_date_created TIMESTAMP,
                                            lm_last_modified_by_id UUID,
                                            lm_last_modified_by VARCHAR(255),
                                            lm_last_modified_date TIMESTAMP,
                                            lm_reviewed_by VARCHAR(255),
                                            lm_reviewed_by_id UUID,
                                            lm_reviewed_date TIMESTAMP,
                                            lm_deleted_date TIMESTAMP,
                                            lm_deleted_by_id UUID,
                                            lm_delete_by VARCHAR(255),
                                            lm_request_status VARCHAR(255),
                                            lm_loan_request_type VARCHAR(255),
                                            lm_equity_contribution NUMERIC,
                                            lm_is_equity_req BOOLEAN,
                                            lm_repayment_frequency VARCHAR(255),
                                            lm_repayment_frequency_period VARCHAR(255),
                                            lm_repayment_frequency_start_date VARCHAR(255),
                                            lm_repayment_frequency_value VARCHAR(255),
                                            lm_repayment_pattern VARCHAR(255),
                                            lm_disbursement_account_ledger_id VARCHAR(255),
                                            lm_customer_category VARCHAR(255) NOT NULL,
                                            lm_loan_account VARCHAR(255),
                                            lm_is_notification_enabled BOOLEAN,
                                            lm_supporting_document VARCHAR(255),
                                            lm_currency VARCHAR(255),
                                            lm_channel VARCHAR(255),
                                            lm_application_stage VARCHAR(255),
                                            lm_disbursement_account_source VARCHAR(255),
                                            lm_interest_accrual_option VARCHAR(255),
                                            lm_product_id UUID,
                                            lm_product_type UUID,
                                            lm_initiator_branch VARCHAR(255),
                                            lm_reviewer_branch VARCHAR(255),
                                            lm_reviewer VARCHAR(255),
                                            lm_reviewer_comment VARCHAR(255),
                                            lm_product_name VARCHAR(255),
                                            lm_is_draft BOOLEAN,
                                            lm_is_request BOOLEAN,
                                            lm_is_record BOOLEAN,
                                            lm_relationship_officer VARCHAR(255),
                                            lm_relationship_officer_name VARCHAR(255),
                                            lm_is_super_user BOOLEAN,
                                            lm_is_staff BOOLEAN,
                                            lm_disbursed VARCHAR(255),
                                            lm_custom_start_date TIMESTAMP,
                                            lm_custom_tenor VARCHAR(255),
                                            lm_custom_tenor_duration VARCHAR(255),
                                            lm_loan_type_name VARCHAR(255),
                                            lm_loan_type_id UUID,
                                            lm_is_tranches_enabled BOOLEAN,
                                            lm_interest_value_effective_date VARCHAR(255),
                                            lm_interest_value_scheduled_date TIMESTAMP,
                                            lm_changed_columns VARCHAR(255),
                                            lm_account_id VARCHAR(255),
                                            lm_tranches JSONB,
                                            lm_loan_id UUID,
                                            lm_maturity_date TIMESTAMP,
                                            lm_customer_branch VARCHAR(255)
);

-- Indexes
CREATE INDEX idx_lm_loan_management_request_lm_customer_id ON lm_loan_management_request (lm_customer_id);
CREATE INDEX idx_lm_loan_management_request_lm_status ON lm_loan_management_request (lm_status);
CREATE INDEX idx_lm_loan_management_request_lm_created_by_id ON lm_loan_management_request (lm_created_by_id);
CREATE INDEX idx_lm_loan_management_request_lm_loan_id ON lm_loan_management_request (lm_loan_id);


CREATE TABLE IF NOT EXISTS lm_loan_restructuring (
                                       lm_id UUID PRIMARY KEY,
                                       lm_customer_name VARCHAR(255) NOT NULL,
                                       lm_customer_id VARCHAR(255) NOT NULL,
                                       lm_acct_no VARCHAR(255) NOT NULL,
                                       lm_bvn VARCHAR(255) NOT NULL,
                                       lm_loan_id UUID,
                                       lm_old_loan_id UUID NOT NULL,
                                       lm_loan_request_id UUID NOT NULL,
                                       lm_old_principal NUMERIC NOT NULL,
                                       lm_new_principal NUMERIC,
                                       lm_total_outstanding_balance NUMERIC,
                                       lm_total_penalty_accrued NUMERIC,
                                       lm_total_interest_accrued NUMERIC,
                                       lm_total_principal_owed NUMERIC,
                                       lm_old_interest_rate NUMERIC,
                                       lm_new_interest_rate NUMERIC,
                                       lm_old_tenor_value INTEGER,
                                       lm_new_tenor_value INTEGER,
                                       lm_old_tenor_period VARCHAR(255),
                                       lm_new_tenor_period VARCHAR(255),
                                       status VARCHAR(255),
                                       lm_approved_date TIMESTAMP,
                                       lm_created_by VARCHAR(255),
                                       lm_created_by_id UUID,
                                       lm_date_created TIMESTAMP,
                                       lm_last_modified_by_id UUID,
                                       lm_last_modified_by VARCHAR(255),
                                       lm_last_modified_date TIMESTAMP,
                                       lm_reviewed_by VARCHAR(255),
                                       lm_reviewed_by_id UUID,
                                       lm_reviewed_date TIMESTAMP,
                                       lm_deleted_date TIMESTAMP,
                                       lm_deleted_by_id UUID,
                                       lm_delete_by VARCHAR(255),
                                       lm_initiator_branch VARCHAR(255),
                                       lm_reviewer_branch VARCHAR(255),
                                       lm_reviewer_comment VARCHAR(255)
);

-- Indexes
CREATE INDEX idx_lm_loan_restructuring_lm_loan_id ON lm_loan_restructuring (lm_loan_id);
CREATE INDEX idx_lm_loan_restructuring_lm_loan_request_id ON lm_loan_restructuring (lm_loan_request_id);


CREATE TABLE IF NOT EXISTS lm_overdraft_contract (
                                       lm_id UUID PRIMARY KEY,
                                       lm_product_id UUID,
                                       lm_product_name VARCHAR(255),
                                       lm_customer_id UUID,
                                       lm_account_name VARCHAR(255),
                                       lm_account_number VARCHAR(255),
                                       lm_account_uuid UUID,
                                       lm_max_principal_limit DOUBLE PRECISION,
                                       lm_min_principal_limit DOUBLE PRECISION,
                                       lm_total_principal DOUBLE PRECISION,
                                       lm_interest_rate INTEGER,
                                       lm_status VARCHAR(255),
                                       lm_currency VARCHAR(255),
                                       lm_due_date_duration VARCHAR(255),
                                       lm_due_date_duration_value INTEGER,
                                       lm_date_created TIMESTAMP,
                                       lm_date_updated TIMESTAMP
);


CREATE TABLE IF NOT EXISTS lm_overdraft_session (
                                      lm_id UUID PRIMARY KEY,
                                      lm_overdraft_id UUID,
                                      lm_principal DOUBLE PRECISION,
                                      lm_accrued_interest DOUBLE PRECISION,
                                      lm_taxes_and_charges DOUBLE PRECISION,
                                      lm_penalty DOUBLE PRECISION,
                                      lm_principal_paid DOUBLE PRECISION,
                                      lm_interest_paid DOUBLE PRECISION,
                                      lm_taxes_and_charges_paid DOUBLE PRECISION,
                                      lm_penalty_paid DOUBLE PRECISION,
                                      lm_status VARCHAR(255),
                                      lm_due_date TIMESTAMP,
                                      lm_date_created TIMESTAMP,
                                      lm_date_updated TIMESTAMP
);


CREATE TABLE IF NOT EXISTS lm_overdraft_transaction (
                                          lm_id UUID PRIMARY KEY,
                                          lm_overdraft_session_id UUID,
                                          lm_value DOUBLE PRECISION,
                                          lm_transaction_type VARCHAR(255),
                                          lm_date_created TIMESTAMP
);

CREATE TABLE IF NOT EXISTS lm_eod_record (
                               lm_id UUID PRIMARY KEY,
                               lm_loan_id UUID NOT NULL,
                               lm_run_date DATE NOT NULL,
                               lm_status VARCHAR(255),
                               lm_message TEXT,
                               lm_data_dump TEXT,
                               lm_run_by VARCHAR(255),
                               lm_run_by_id UUID,
                               lm_created_at TIMESTAMP NOT NULL
);

-- Indexes
CREATE INDEX idx_lm_eod_record_lm_loan_id ON lm_eod_record (lm_loan_id);
CREATE INDEX idx_lm_eod_record_lm_run_by_id ON lm_eod_record (lm_run_by_id);

