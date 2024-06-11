-- Rename the table
ALTER TABLE Loan RENAME TO lm_loan;

-- Rename the columns
ALTER TABLE lm_loan RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan RENAME COLUMN customer_name TO lm_customer_name;
ALTER TABLE lm_loan RENAME COLUMN customer_id TO lm_customer_id;
ALTER TABLE lm_loan RENAME COLUMN acct_no TO lm_acct_no;
ALTER TABLE lm_loan RENAME COLUMN bvn TO lm_bvn;
ALTER TABLE lm_loan RENAME COLUMN turnover_earn_period TO lm_turnover_earn_period;
ALTER TABLE lm_loan RENAME COLUMN turnover_earning_type TO lm_turnover_earning_type;
ALTER TABLE lm_loan RENAME COLUMN turnover_duration TO lm_turnover_duration;
ALTER TABLE lm_loan RENAME COLUMN earn_value TO lm_earn_value;
ALTER TABLE lm_loan RENAME COLUMN product_purpose TO lm_product_purpose;
ALTER TABLE lm_loan RENAME COLUMN principal TO lm_principal;
ALTER TABLE lm_loan RENAME COLUMN disburse_amount TO lm_disburse_amount;
ALTER TABLE lm_loan RENAME COLUMN interest_rate TO lm_interest_rate;
ALTER TABLE lm_loan RENAME COLUMN tenor_value TO lm_tenor_value;
ALTER TABLE lm_loan RENAME COLUMN tenor_period TO lm_tenor_period;
ALTER TABLE lm_loan RENAME COLUMN is_moratorium_req TO lm_is_moratorium_req;
ALTER TABLE lm_loan RENAME COLUMN moratorium_value TO lm_moratorium_value;
ALTER TABLE lm_loan RENAME COLUMN moratorium_period TO lm_moratorium_period;
ALTER TABLE lm_loan RENAME COLUMN moratorium_duration TO lm_moratorium_duration;
ALTER TABLE lm_loan RENAME COLUMN is_grace_req TO lm_is_grace_req;
ALTER TABLE lm_loan RENAME COLUMN grace_value TO lm_grace_value;
ALTER TABLE lm_loan RENAME COLUMN grace_period TO lm_grace_period;
ALTER TABLE lm_loan RENAME COLUMN disburse_methd TO lm_disburse_methd;
ALTER TABLE lm_loan RENAME COLUMN disburse_acct TO lm_disburse_acct;
ALTER TABLE lm_loan RENAME COLUMN disburse_date TO lm_disburse_date;
ALTER TABLE lm_loan RENAME COLUMN moratorium_expiry_date TO lm_moratorium_expiry_date;
ALTER TABLE lm_loan RENAME COLUMN other_acct_no TO lm_other_acct_no;
ALTER TABLE lm_loan RENAME COLUMN is_disburse_not_req TO lm_is_disburse_not_req;
ALTER TABLE lm_loan RENAME COLUMN notification_channel TO lm_notification_channel;
ALTER TABLE lm_loan RENAME COLUMN email TO lm_email;
ALTER TABLE lm_loan RENAME COLUMN repayment_channel TO lm_repayment_channel;
ALTER TABLE lm_loan RENAME COLUMN repayment_source TO lm_repayment_source;
ALTER TABLE lm_loan RENAME COLUMN repayment_acct TO lm_repayment_acct;
ALTER TABLE lm_loan RENAME COLUMN status TO lm_status;
ALTER TABLE lm_loan RENAME COLUMN tenant_id TO lm_tenant_id;
ALTER TABLE lm_loan RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan RENAME COLUMN reviewed_by TO lm_reviewed_by;
ALTER TABLE lm_loan RENAME COLUMN reviewed_by_id TO lm_reviewed_by_id;
ALTER TABLE lm_loan RENAME COLUMN reviewed_date TO lm_reviewed_date;
ALTER TABLE lm_loan RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_loan RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_loan RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_loan RENAME COLUMN request_status TO lm_request_status;
ALTER TABLE lm_loan RENAME COLUMN loan_request_type TO lm_loan_request_type;
ALTER TABLE lm_loan RENAME COLUMN equity_contribution TO lm_equity_contribution;
ALTER TABLE lm_loan RENAME COLUMN is_equity_req TO lm_is_equity_req;
ALTER TABLE lm_loan RENAME COLUMN repayment_frequency TO lm_repayment_frequency;
ALTER TABLE lm_loan RENAME COLUMN repayment_pattern TO lm_repayment_pattern;
ALTER TABLE lm_loan RENAME COLUMN disbursement_account_ledger_id TO lm_disbursement_account_ledger_id;
ALTER TABLE lm_loan RENAME COLUMN customer_category TO lm_customer_category;
ALTER TABLE lm_loan RENAME COLUMN loan_account TO lm_loan_account;
ALTER TABLE lm_loan RENAME COLUMN old_data TO lm_old_data;
ALTER TABLE lm_loan RENAME COLUMN is_notification_enabled TO lm_is_notification_enabled;
ALTER TABLE lm_loan RENAME COLUMN supporting_document TO lm_supporting_document;
ALTER TABLE lm_loan RENAME COLUMN currency TO lm_currency;
ALTER TABLE lm_loan RENAME COLUMN channel TO lm_channel;
ALTER TABLE lm_loan RENAME COLUMN draft_level TO lm_draft_level;
ALTER TABLE lm_loan RENAME COLUMN application_stage TO lm_application_stage;
ALTER TABLE lm_loan RENAME COLUMN disbursement_account_source TO lm_disbursement_account_source;
ALTER TABLE lm_loan RENAME COLUMN interest_accrual_option TO lm_interest_accrual_option;
ALTER TABLE lm_loan RENAME COLUMN product_id TO lm_product_id;
ALTER TABLE lm_loan RENAME COLUMN product_type TO lm_product_type;
ALTER TABLE lm_loan RENAME COLUMN initiator_branch TO lm_initiator_branch;
ALTER TABLE lm_loan RENAME COLUMN reviewer_branch TO lm_reviewer_branch;
ALTER TABLE lm_loan RENAME COLUMN reviewer TO lm_reviewer;
ALTER TABLE lm_loan RENAME COLUMN reviewer_comment TO lm_reviewer_comment;
ALTER TABLE lm_loan RENAME COLUMN product_name TO lm_product_name;
ALTER TABLE lm_loan RENAME COLUMN is_draft TO lm_is_draft;
ALTER TABLE lm_loan RENAME COLUMN is_request TO lm_is_request;
ALTER TABLE lm_loan RENAME COLUMN is_record TO lm_is_record;
ALTER TABLE lm_loan RENAME COLUMN relationship_officer TO lm_relationship_officer;
ALTER TABLE lm_loan RENAME COLUMN relationship_officer_name TO lm_relationship_officer_name;
ALTER TABLE lm_loan RENAME COLUMN is_super_user TO lm_is_super_user;
ALTER TABLE lm_loan RENAME COLUMN is_staff TO lm_is_staff;
ALTER TABLE lm_loan RENAME COLUMN picked TO lm_picked;
ALTER TABLE lm_loan RENAME COLUMN picked_date_time TO lm_picked_date_time;
ALTER TABLE lm_loan RENAME COLUMN disbursed TO lm_disbursed;
ALTER TABLE lm_loan RENAME COLUMN retry_count TO lm_retry_count;
ALTER TABLE lm_loan RENAME COLUMN next_retry_time TO lm_next_retry_time;
ALTER TABLE lm_loan RENAME COLUMN custom_start_date TO lm_custom_start_date;
ALTER TABLE lm_loan RENAME COLUMN custom_tenor TO lm_custom_tenor;
ALTER TABLE lm_loan RENAME COLUMN custom_tenor_duration TO lm_custom_tenor_duration;
ALTER TABLE lm_loan RENAME COLUMN loan_type_name TO lm_loan_type_name;
ALTER TABLE lm_loan RENAME COLUMN loan_type_id TO lm_loan_type_id;
ALTER TABLE lm_loan RENAME COLUMN is_tranches_enabled TO lm_is_tranches_enabled;
ALTER TABLE lm_loan RENAME COLUMN interest_value_effective_date TO lm_interest_value_effective_date;
ALTER TABLE lm_loan RENAME COLUMN interest_value_scheduled_date TO lm_interest_value_scheduled_date;
ALTER TABLE lm_loan RENAME COLUMN changed_columns TO lm_changed_columns;
ALTER TABLE lm_loan RENAME COLUMN account_id TO lm_account_id;
ALTER TABLE lm_loan RENAME COLUMN maturity_date TO lm_maturity_date;
ALTER TABLE lm_loan RENAME COLUMN customer_branch TO lm_customer_branch;



----- loan_management_request-----------
-- Rename the table
ALTER TABLE loan_management_request RENAME TO lm_loan_management_request;

ALTER TABLE lm_loan_management_request RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN customer_name TO lm_customer_name;
ALTER TABLE lm_loan_management_request RENAME COLUMN customer_id TO lm_customer_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN acct_no TO lm_acct_no;
ALTER TABLE lm_loan_management_request RENAME COLUMN bvn TO lm_bvn;
ALTER TABLE lm_loan_management_request RENAME COLUMN turnover_earn_period TO lm_turnover_earn_period;
ALTER TABLE lm_loan_management_request RENAME COLUMN turnover_earning_type TO lm_turnover_earning_type;
ALTER TABLE lm_loan_management_request RENAME COLUMN turnover_duration TO lm_turnover_duration;
ALTER TABLE lm_loan_management_request RENAME COLUMN earn_value TO lm_earn_value;
ALTER TABLE lm_loan_management_request RENAME COLUMN product_purpose TO lm_product_purpose;
ALTER TABLE lm_loan_management_request RENAME COLUMN principal TO lm_principal;
ALTER TABLE lm_loan_management_request RENAME COLUMN disburse_amount TO lm_disburse_amount;
ALTER TABLE lm_loan_management_request RENAME COLUMN interest_rate TO lm_interest_rate;
ALTER TABLE lm_loan_management_request RENAME COLUMN tenor_value TO lm_tenor_value;
ALTER TABLE lm_loan_management_request RENAME COLUMN tenor_period TO lm_tenor_period;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_moratorium_req TO lm_is_moratorium_req;
ALTER TABLE lm_loan_management_request RENAME COLUMN moratorium_value TO lm_moratorium_value;
ALTER TABLE lm_loan_management_request RENAME COLUMN moratorium_period TO lm_moratorium_period;
ALTER TABLE lm_loan_management_request RENAME COLUMN moratorium_duration TO lm_moratorium_duration;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_grace_req TO lm_is_grace_req;
ALTER TABLE lm_loan_management_request RENAME COLUMN grace_value TO lm_grace_value;
ALTER TABLE lm_loan_management_request RENAME COLUMN grace_period TO lm_grace_period;
ALTER TABLE lm_loan_management_request RENAME COLUMN disburse_methd TO lm_disburse_methd;
ALTER TABLE lm_loan_management_request RENAME COLUMN disburse_acct TO lm_disburse_acct;
ALTER TABLE lm_loan_management_request RENAME COLUMN disburse_date TO lm_disburse_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN other_acct_no TO lm_other_acct_no;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_disburse_not_req TO lm_is_disburse_not_req;
ALTER TABLE lm_loan_management_request RENAME COLUMN notification_channel TO lm_notification_channel;
ALTER TABLE lm_loan_management_request RENAME COLUMN email TO lm_email;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_channel TO lm_repayment_channel;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_source TO lm_repayment_source;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_acct TO lm_repayment_acct;
ALTER TABLE lm_loan_management_request RENAME COLUMN status TO lm_status;
ALTER TABLE lm_loan_management_request RENAME COLUMN tenant_id TO lm_tenant_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_management_request RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_management_request RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan_management_request RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewed_by TO lm_reviewed_by;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewed_by_id TO lm_reviewed_by_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewed_date TO lm_reviewed_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_loan_management_request RENAME COLUMN request_status TO lm_request_status;
ALTER TABLE lm_loan_management_request RENAME COLUMN loan_request_type TO lm_loan_request_type;
ALTER TABLE lm_loan_management_request RENAME COLUMN equity_contribution TO lm_equity_contribution;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_equity_req TO lm_is_equity_req;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_frequency TO lm_repayment_frequency;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_frequency_period TO lm_repayment_frequency_period;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_frequency_start_date TO lm_repayment_frequency_start_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_frequency_value TO lm_repayment_frequency_value;
ALTER TABLE lm_loan_management_request RENAME COLUMN repayment_pattern TO lm_repayment_pattern;
ALTER TABLE lm_loan_management_request RENAME COLUMN disbursement_account_ledger_id TO lm_disbursement_account_ledger_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN customer_category TO lm_customer_category;
ALTER TABLE lm_loan_management_request RENAME COLUMN loan_account TO lm_loan_account;
ALTER TABLE lm_loan_management_request RENAME COLUMN old_data TO lm_old_data;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_notification_enabled TO lm_is_notification_enabled;
ALTER TABLE lm_loan_management_request RENAME COLUMN supporting_document TO lm_supporting_document;
ALTER TABLE lm_loan_management_request RENAME COLUMN currency TO lm_currency;
ALTER TABLE lm_loan_management_request RENAME COLUMN channel TO lm_channel;
ALTER TABLE lm_loan_management_request RENAME COLUMN draft_level TO lm_draft_level;
ALTER TABLE lm_loan_management_request RENAME COLUMN application_stage TO lm_application_stage;
ALTER TABLE lm_loan_management_request RENAME COLUMN disbursement_account_source TO lm_disbursement_account_source;
ALTER TABLE lm_loan_management_request RENAME COLUMN interest_accrual_option TO lm_interest_accrual_option;
ALTER TABLE lm_loan_management_request RENAME COLUMN product_id TO lm_product_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN product_type TO lm_product_type;
ALTER TABLE lm_loan_management_request RENAME COLUMN initiator_branch TO lm_initiator_branch;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewer_branch TO lm_reviewer_branch;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewer TO lm_reviewer;
ALTER TABLE lm_loan_management_request RENAME COLUMN reviewer_comment TO lm_reviewer_comment;
ALTER TABLE lm_loan_management_request RENAME COLUMN product_name TO lm_product_name;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_draft TO lm_is_draft;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_request TO lm_is_request;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_record TO lm_is_record;
ALTER TABLE lm_loan_management_request RENAME COLUMN relationship_officer TO lm_relationship_officer;
ALTER TABLE lm_loan_management_request RENAME COLUMN relationship_officer_name TO lm_relationship_officer_name;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_super_user TO lm_is_super_user;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_staff TO lm_is_staff;
ALTER TABLE lm_loan_management_request RENAME COLUMN picked TO lm_picked;
ALTER TABLE lm_loan_management_request RENAME COLUMN picked_date_time TO lm_picked_date_time;
ALTER TABLE lm_loan_management_request RENAME COLUMN disbursed TO lm_disbursed;
ALTER TABLE lm_loan_management_request RENAME COLUMN retry_count TO lm_retry_count;
ALTER TABLE lm_loan_management_request RENAME COLUMN next_retry_time TO lm_next_retry_time;
ALTER TABLE lm_loan_management_request RENAME COLUMN custom_start_date TO lm_custom_start_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN custom_tenor TO lm_custom_tenor;
ALTER TABLE lm_loan_management_request RENAME COLUMN custom_tenor_duration TO lm_custom_tenor_duration;
ALTER TABLE lm_loan_management_request RENAME COLUMN loan_type_name TO lm_loan_type_name;
ALTER TABLE lm_loan_management_request RENAME COLUMN loan_type_id TO lm_loan_type_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN is_tranches_enabled TO lm_is_tranches_enabled;
ALTER TABLE lm_loan_management_request RENAME COLUMN interest_value_effective_date TO lm_interest_value_effective_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN interest_value_scheduled_date TO lm_interest_value_scheduled_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN changed_columns TO lm_changed_columns;
ALTER TABLE lm_loan_management_request RENAME COLUMN account_id TO lm_account_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN tranches TO lm_tranches;
ALTER TABLE lm_loan_management_request RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_loan_management_request RENAME COLUMN maturity_date TO lm_maturity_date;
ALTER TABLE lm_loan_management_request RENAME COLUMN customer_branch TO lm_customer_branch;

---disbursement_method-----
ALTER TABLE disbursement_method RENAME TO lm_disbursement_method;

ALTER TABLE lm_disbursement_method RENAME COLUMN id TO lm_id;
ALTER TABLE lm_disbursement_method RENAME COLUMN disbursement_name TO lm_disbursement_name;
ALTER TABLE lm_disbursement_method RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_disbursement_method RENAME COLUMN is_disbursement_date_required TO lm_is_disbursement_date_required;
ALTER TABLE lm_disbursement_method RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_disbursement_method RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_disbursement_method RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_disbursement_method RENAME COLUMN last_modified_date TO lm_last_modified_date;

----eod_record------------
ALTER TABLE eod_record RENAME TO lm_eod_record;

ALTER TABLE lm_eod_record RENAME COLUMN id TO lm_id;
ALTER TABLE lm_eod_record RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_eod_record RENAME COLUMN run_date TO lm_run_date;
ALTER TABLE lm_eod_record RENAME COLUMN status TO lm_status;
ALTER TABLE lm_eod_record RENAME COLUMN message TO lm_message;
ALTER TABLE lm_eod_record RENAME COLUMN data_dump TO lm_data_dump;
ALTER TABLE lm_eod_record RENAME COLUMN run_by TO lm_run_by;
ALTER TABLE lm_eod_record RENAME COLUMN run_by_id TO lm_run_by_id;
ALTER TABLE lm_eod_record RENAME COLUMN created_at TO lm_created_at;


-- Rename the table
ALTER TABLE loan_activity RENAME TO lm_loan_activity;

-- Rename the columns
ALTER TABLE lm_loan_activity RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_activity RENAME COLUMN comment_text TO lm_comment_text;
ALTER TABLE lm_loan_activity RENAME COLUMN action TO lm_action;
ALTER TABLE lm_loan_activity RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan_activity RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_activity RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_activity RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan_activity RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan_activity RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan_activity RENAME COLUMN tenant_id TO lm_tenant_id;
ALTER TABLE lm_loan_activity RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_loan_activity RENAME COLUMN next_action TO lm_next_action;


-- Rename the table
ALTER TABLE loan_asset RENAME TO lm_loan_asset;

-- Rename the columns
ALTER TABLE lm_loan_asset RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_asset RENAME COLUMN asset_id TO lm_asset_id;
ALTER TABLE lm_loan_asset RENAME COLUMN asset_name TO lm_asset_name;
ALTER TABLE lm_loan_asset RENAME COLUMN asset_value TO lm_asset_value;
ALTER TABLE lm_loan_asset RENAME COLUMN address TO lm_address;
ALTER TABLE lm_loan_asset RENAME COLUMN file_name TO lm_file_name;
ALTER TABLE lm_loan_asset RENAME COLUMN file_url TO lm_file_url;
ALTER TABLE lm_loan_asset RENAME COLUMN request_id TO lm_request_id;
ALTER TABLE lm_loan_asset RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_loan_asset RENAME COLUMN document_content TO lm_document_content;
ALTER TABLE lm_loan_asset RENAME COLUMN collateral_id TO lm_collateral_id;
ALTER TABLE lm_loan_asset RENAME COLUMN collateral_type TO lm_collateral_type;


-- Rename the table
ALTER TABLE loan_disbursements RENAME TO lm_loan_disbursements;

-- Rename the columns
ALTER TABLE lm_loan_disbursements RENAME COLUMN id TO lm_disbursement_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN percentage TO lm_percentage;
ALTER TABLE lm_loan_disbursements RENAME COLUMN disburse_methd TO lm_disburse_method;
ALTER TABLE lm_loan_disbursements RENAME COLUMN amount TO lm_amount;
ALTER TABLE lm_loan_disbursements RENAME COLUMN tranch_id TO lm_tranch_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN scheduled_disbursement_date TO lm_scheduled_disbursement_date;
ALTER TABLE lm_loan_disbursements RENAME COLUMN disbursed_date TO lm_disbursed_date;
ALTER TABLE lm_loan_disbursements RENAME COLUMN status TO lm_disbursement_status;
ALTER TABLE lm_loan_disbursements RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_disbursements RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_disbursements RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan_disbursements RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan_disbursements RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_loan_disbursements RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_loan_disbursements RENAME COLUMN journal_request_body TO lm_journal_request_body;
ALTER TABLE lm_loan_disbursements RENAME COLUMN journal_response_body TO lm_journal_response_body;
ALTER TABLE lm_loan_disbursements RENAME COLUMN transaction_reversal_body TO lm_transaction_reversal_body;
ALTER TABLE lm_loan_disbursements RENAME COLUMN is_transaction_reversed TO lm_is_transaction_reversed;
ALTER TABLE lm_loan_disbursements RENAME COLUMN is_disbursed TO lm_is_disbursed;
ALTER TABLE lm_loan_disbursements RENAME COLUMN request_id TO lm_request_id;
ALTER TABLE lm_loan_disbursements RENAME COLUMN loan_id TO lm_loan_id;


-- Rename the table
ALTER TABLE loan_restructuring RENAME TO lm_loan_restructuring;

-- Rename the columns
ALTER TABLE lm_loan_restructuring RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN customer_name TO lm_customer_name;
ALTER TABLE lm_loan_restructuring RENAME COLUMN customer_id TO lm_customer_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN acct_no TO lm_acct_no;
ALTER TABLE lm_loan_restructuring RENAME COLUMN bvn TO lm_bvn;
ALTER TABLE lm_loan_restructuring RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN old_loan_id TO lm_old_loan_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN loan_request_id TO lm_loan_request_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN old_principal TO lm_old_principal;
ALTER TABLE lm_loan_restructuring RENAME COLUMN new_principal TO lm_new_principal;
ALTER TABLE lm_loan_restructuring RENAME COLUMN total_outstanding_balance TO lm_total_outstanding_balance;
ALTER TABLE lm_loan_restructuring RENAME COLUMN total_penalty_accrued TO lm_total_penalty_accrued;
ALTER TABLE lm_loan_restructuring RENAME COLUMN total_interest_accrued TO lm_total_interest_accrued;
ALTER TABLE lm_loan_restructuring RENAME COLUMN total_principal_owed TO lm_total_principal_owed;
ALTER TABLE lm_loan_restructuring RENAME COLUMN old_interest_rate TO lm_old_interest_rate;
ALTER TABLE lm_loan_restructuring RENAME COLUMN new_interest_rate TO lm_new_interest_rate;
ALTER TABLE lm_loan_restructuring RENAME COLUMN old_tenor_value TO lm_old_tenor_value;
ALTER TABLE lm_loan_restructuring RENAME COLUMN new_tenor_value TO lm_new_tenor_value;
ALTER TABLE lm_loan_restructuring RENAME COLUMN old_tenor_period TO lm_old_tenor_period;
ALTER TABLE lm_loan_restructuring RENAME COLUMN new_tenor_period TO lm_new_tenor_period;
ALTER TABLE lm_loan_restructuring RENAME COLUMN status TO lm_status;
ALTER TABLE lm_loan_restructuring RENAME COLUMN approved_date TO lm_approval_date;
ALTER TABLE lm_loan_restructuring RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_restructuring RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_restructuring RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan_restructuring RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan_restructuring RENAME COLUMN reviewed_by TO lm_reviewed_by;
ALTER TABLE lm_loan_restructuring RENAME COLUMN reviewed_by_id TO lm_reviewed_by_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN reviewed_date TO lm_reviewed_date;
ALTER TABLE lm_loan_restructuring RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_loan_restructuring RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_loan_restructuring RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_loan_restructuring RENAME COLUMN initiator_branch TO lm_initiator_branch;
ALTER TABLE lm_loan_restructuring RENAME COLUMN reviewer_branch TO lm_reviewer_branch;
ALTER TABLE lm_loan_restructuring RENAME COLUMN reviewer_comment TO lm_reviewer_comment;


-- Rename the table
ALTER TABLE loan_repayment_schedule RENAME TO lm_loan_repayment_schedule;

-- Rename the columns
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN due_date TO lm_due_date;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN grace_period TO lm_grace_period;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN total_amount TO lm_total_amount;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN principal TO lm_principal;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN interest TO lm_interest;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN fees TO lm_fees;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN penalty TO lm_penalty;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN total_amount_paid TO lm_total_amount_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN principal_paid TO lm_principal_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN interest_accrued TO lm_interest_accrued;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN fees_accrued TO lm_fees_accrued;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN penalty_accrued TO lm_penalty_accrued;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN interest_paid TO lm_interest_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN fees_paid TO lm_fees_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN taxes TO lm_taxes;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN taxes_paid TO lm_taxes_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN penalty_paid TO lm_penalty_paid;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN payment_status TO lm_payment_status;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN tenant_id TO lm_tenant_id;
ALTER TABLE lm_loan_repayment_schedule RENAME COLUMN loan_id TO lm_loan_id;


-- Rename the table
ALTER TABLE equity_contribution RENAME TO lm_equity_contribution;

-- Rename the columns
ALTER TABLE lm_equity_contribution RENAME COLUMN id TO lm_id;
ALTER TABLE lm_equity_contribution RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_equity_contribution RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_equity_contribution RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_equity_contribution RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_equity_contribution RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_equity_contribution RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_equity_contribution RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_equity_contribution RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_equity_contribution RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_equity_contribution RENAME COLUMN journal_request_body TO lm_journal_request_body;
ALTER TABLE lm_equity_contribution RENAME COLUMN journal_response_body TO lm_journal_response_body;
ALTER TABLE lm_equity_contribution RENAME COLUMN transaction_reversal_body TO lm_transaction_reversal_body;
ALTER TABLE lm_equity_contribution RENAME COLUMN is_transaction_reversed TO lm_is_transaction_reversed;
ALTER TABLE lm_equity_contribution RENAME COLUMN is_transaction_success TO lm_is_transaction_success;
ALTER TABLE lm_equity_contribution RENAME COLUMN request_id TO lm_request_id;
ALTER TABLE lm_equity_contribution RENAME COLUMN loan_id TO lm_loan_id;


-- Rename the table
ALTER TABLE charge_and_tax RENAME TO lm_charge_and_tax;

-- Rename the columns
ALTER TABLE lm_charge_and_tax RENAME COLUMN id TO lm_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN charge_type TO lm_charge_type;
ALTER TABLE lm_charge_and_tax RENAME COLUMN charge TO lm_charge;
ALTER TABLE lm_charge_and_tax RENAME COLUMN unit TO lm_unit;
ALTER TABLE lm_charge_and_tax RENAME COLUMN apply TO lm_apply;
ALTER TABLE lm_charge_and_tax RENAME COLUMN initiate_charge_deduction TO lm_initiate_charge_deduction;
ALTER TABLE lm_charge_and_tax RENAME COLUMN charge_amount_type TO lm_charge_amount_type;
ALTER TABLE lm_charge_and_tax RENAME COLUMN initiate_charge_after TO lm_initiate_charge_after;
ALTER TABLE lm_charge_and_tax RENAME COLUMN percent_charge TO lm_percent_charge;
ALTER TABLE lm_charge_and_tax RENAME COLUMN deduction_pattern TO lm_deduction_pattern;
ALTER TABLE lm_charge_and_tax RENAME COLUMN period TO lm_period;
ALTER TABLE lm_charge_and_tax RENAME COLUMN period_num TO lm_period_num;
ALTER TABLE lm_charge_and_tax RENAME COLUMN posting_frequency TO lm_posting_frequency;
ALTER TABLE lm_charge_and_tax RENAME COLUMN name TO lm_name;
ALTER TABLE lm_charge_and_tax RENAME COLUMN description TO lm_description;
ALTER TABLE lm_charge_and_tax RENAME COLUMN code TO lm_code;
ALTER TABLE lm_charge_and_tax RENAME COLUMN type TO lm_type;
ALTER TABLE lm_charge_and_tax RENAME COLUMN ledger TO lm_ledger;
ALTER TABLE lm_charge_and_tax RENAME COLUMN created_by_id TO lm_created_by_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_charge_and_tax RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_charge_and_tax RENAME COLUMN last_modified_by_id TO lm_last_modified_by_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN last_modified_by TO lm_last_modified_by;
ALTER TABLE lm_charge_and_tax RENAME COLUMN last_modified_date TO lm_last_modified_date;
ALTER TABLE lm_charge_and_tax RENAME COLUMN is_journal_posted TO lm_is_journal_posted;
ALTER TABLE lm_charge_and_tax RENAME COLUMN transaction_reversed TO lm_transaction_reversed;
ALTER TABLE lm_charge_and_tax RENAME COLUMN transaction_response_body TO lm_transaction_response_body;
ALTER TABLE lm_charge_and_tax RENAME COLUMN charge_tax_request_json TO lm_charge_tax_request_json;
ALTER TABLE lm_charge_and_tax RENAME COLUMN charge_tax_response_json TO lm_charge_tax_response_json;
ALTER TABLE lm_charge_and_tax RENAME COLUMN tenant_id TO lm_tenant_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN deleted_date TO lm_deleted_date;
ALTER TABLE lm_charge_and_tax RENAME COLUMN deleted_by_id TO lm_deleted_by_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN delete_by TO lm_delete_by;
ALTER TABLE lm_charge_and_tax RENAME COLUMN disbursement_id TO lm_disbursement_id;
ALTER TABLE lm_charge_and_tax RENAME COLUMN loan_id TO lm_loan_id;


-- Rename the table
ALTER TABLE loan_liquidation RENAME TO lm_loan_liquidation;

-- Rename the columns
ALTER TABLE lm_loan_liquidation RENAME COLUMN id TO lm_id;
ALTER TABLE lm_loan_liquidation RENAME COLUMN liquidation_event TO lm_liquidation_event;
ALTER TABLE lm_loan_liquidation RENAME COLUMN loan_id TO lm_loan_id;
ALTER TABLE lm_loan_liquidation RENAME COLUMN loan_request_id TO lm_loan_request_id;
ALTER TABLE lm_loan_liquidation RENAME COLUMN principal TO lm_principal;
ALTER TABLE lm_loan_liquidation RENAME COLUMN accrued_interest TO lm_accrued_interest;
ALTER TABLE lm_loan_liquidation RENAME COLUMN accrued_fee TO lm_accrued_fee;
ALTER TABLE lm_loan_liquidation RENAME COLUMN accrued_penalty TO lm_accrued_penalty;
ALTER TABLE lm_loan_liquidation RENAME COLUMN total_paid_fees TO lm_total_paid_fees;
ALTER TABLE lm_loan_liquidation RENAME COLUMN total_paid_interest TO lm_total_paid_interest;
ALTER TABLE lm_loan_liquidation RENAME COLUMN total_paid_principal TO lm_total_paid_principal;
ALTER TABLE lm_loan_liquidation RENAME COLUMN total_paid_penalty TO lm_total_paid_penalty;
ALTER TABLE lm_loan_liquidation RENAME COLUMN total_outstanding_loan_amount TO lm_total_outstanding_loan_amount;
ALTER TABLE lm_loan_liquidation RENAME COLUMN outstanding_principal TO lm_outstanding_principal;
ALTER TABLE lm_loan_liquidation RENAME COLUMN prepayment_amount TO lm_prepayment_amount;
ALTER TABLE lm_loan_liquidation RENAME COLUMN liquidation_status TO lm_liquidation_status;
ALTER TABLE lm_loan_liquidation RENAME COLUMN created_by TO lm_created_by;
ALTER TABLE lm_loan_liquidation RENAME COLUMN created_by_user_id TO lm_created_by_user_id;
ALTER TABLE lm_loan_liquidation RENAME COLUMN reviewed_by TO lm_reviewed_by;
ALTER TABLE lm_loan_liquidation RENAME COLUMN reviewed_by_user_id TO lm_reviewed_by_user_id;
ALTER TABLE lm_loan_liquidation RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_loan_liquidation RENAME COLUMN date_reviewed TO lm_date_reviewed;
ALTER TABLE lm_loan_liquidation RENAME COLUMN notify_customer TO lm_notify_customer;
ALTER TABLE lm_loan_liquidation RENAME COLUMN reason TO lm_reason;


-- Rename the table
ALTER TABLE overdraft_contract RENAME TO lm_overdraft_contract;

-- Rename the columns
ALTER TABLE lm_overdraft_contract RENAME COLUMN id TO lm_id;
ALTER TABLE lm_overdraft_contract RENAME COLUMN product_id TO lm_product_id;
ALTER TABLE lm_overdraft_contract RENAME COLUMN product_name TO lm_product_name;
ALTER TABLE lm_overdraft_contract RENAME COLUMN customer_id TO lm_customer_id;
ALTER TABLE lm_overdraft_contract RENAME COLUMN account_name TO lm_account_name;
ALTER TABLE lm_overdraft_contract RENAME COLUMN account_number TO lm_account_number;
ALTER TABLE lm_overdraft_contract RENAME COLUMN account_uuid TO lm_account_uuid;
ALTER TABLE lm_overdraft_contract RENAME COLUMN max_principal_limit TO lm_max_principal_limit;
ALTER TABLE lm_overdraft_contract RENAME COLUMN min_principal_limit TO lm_min_principal_limit;
ALTER TABLE lm_overdraft_contract RENAME COLUMN total_principal TO lm_total_principal;
ALTER TABLE lm_overdraft_contract RENAME COLUMN interest_rate TO lm_interest_rate;
ALTER TABLE lm_overdraft_contract RENAME COLUMN status TO lm_status;
ALTER TABLE lm_overdraft_contract RENAME COLUMN currency TO lm_currency;
ALTER TABLE lm_overdraft_contract RENAME COLUMN due_date_duration TO lm_due_date_duration;
ALTER TABLE lm_overdraft_contract RENAME COLUMN due_date_duration_value TO lm_due_date_duration_value;
ALTER TABLE lm_overdraft_contract RENAME COLUMN date_created TO lm_date_created;
ALTER TABLE lm_overdraft_contract RENAME COLUMN date_updated TO lm_date_updated;

