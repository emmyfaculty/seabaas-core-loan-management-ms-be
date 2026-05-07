ALTER TABLE lm_loan
    ADD COLUMN lm_tranche_disbursed_amount DECIMAL(65, 4) NULL;



    ALTER TABLE lm_loan_liquidation
        ADD COLUMN IF NOT EXISTS lm_liquidation_allocation VARCHAR(255) DEFAULT NULL;



        ALTER TABLE lm_loan
            ADD COLUMN IF NOT EXISTS lm_tranche_repayment_strategy VARCHAR(255) DEFAULT NULL;

        ALTER TABLE lm_loan_management_request
            ADD COLUMN IF NOT EXISTS lm_tranche_repayment_strategy VARCHAR(255) DEFAULT NULL;

        ALTER TABLE lm_loan_disbursements
        ALTER COLUMN lm_percentage TYPE NUMERIC(19,2);


        ALTER TABLE lm_loan_disbursements
        ADD COLUMN IF NOT EXISTS lm_allocated_charge_amount NUMERIC(19,2) DEFAULT NULL,
        ADD COLUMN IF NOT EXISTS lm_allocated_tax_amount NUMERIC(19,2) DEFAULT NULL,
        ADD COLUMN IF NOT EXISTS lm_total_deduction_amount NUMERIC(19,2) DEFAULT NULL,
        ADD COLUMN IF NOT EXISTS lm_charge_tax_allocation_body JSONB;




CREATE OR REPLACE VIEW public.vw_interest_accrual_base AS
SELECT
    a."lm_id"                               AS loan_id,
    a."lm_principal"                        AS loan_principal,
    a."lm_loan_account"                     AS loan_account,
    a."lm_currency"                         AS currency,
    a."lm_product_id"                       AS product_id,
    a."lm_disburse_date"                    AS disburse_date,
    a."lm_interest_rate"                    AS interest_rate,
    a."lm_last_successful_eod_date"         AS last_successful_eod_date,
    a."lm_last_successful_eod_schedule_id"  AS last_successful_eod_schedule_id,
    a."lm_last_successful_penal_eod_date"   AS last_successful_penal_eod_date,
    a."lm_repayment_frequency"              AS repayment_frequency,
    a."lm_moratorium_type"                  AS moratorium_type,
    a."lm_status"                           AS loan_record_status,
    a."lm_maturity_date"                    AS maturity_date,
    p."Name"                                AS product_name,
    p."Code"                                AS product_code,
    ae."Name"                               AS accounting_entry_name,
    rs."lm_schedule_start_date"             AS schedule_start_date,
    rs."lm_id"                              AS current_schedule_id,
    rs."lm_opening_principal_balance"       AS opening_principal_balance,
    rs."lm_interest"                        AS interest,
    rs."lm_principal"                       AS principal,
    rs."lm_due_date"                        AS due_date,
    COALESCE(
        rs."lm_schedule_start_date",
        CASE
            WHEN a."lm_repayment_frequency" = 'DAILY' THEN rs."lm_due_date" - INTERVAL '1 day'
            WHEN a."lm_repayment_frequency" = 'WEEKLY' THEN rs."lm_due_date" - INTERVAL '7 day'
            WHEN a."lm_repayment_frequency" = 'MONTHLY' THEN rs."lm_due_date" - INTERVAL '1 month'
            WHEN a."lm_repayment_frequency" = 'QUARTERLY' THEN rs."lm_due_date" - INTERVAL '3 month'
            WHEN a."lm_repayment_frequency" = 'BI_ANNUALLY' THEN rs."lm_due_date" - INTERVAL '6 month'
            WHEN a."lm_repayment_frequency" = 'ANNUALLY' THEN rs."lm_due_date" - INTERVAL '12 month'
            ELSE rs."lm_due_date" - INTERVAL '1 day'
        END
    )                                       AS effective_schedule_start_date,
    rs."lm_payment_status"                  AS payment_status,
    rs."lm_loan_status"                     AS loan_status,
    ledger.receivable_account               AS receivable_account,
    ledger.income_account                   AS income_account
FROM "lm_loan" a
JOIN "lm_loan_repayment_schedule" rs
    ON rs."lm_loan_id" = a."lm_id"
    AND rs."lm_is_deleted" = 'False'
JOIN "cf_Product" p
    ON a."lm_product_id" = p."Id"
JOIN "cf_accountingentry" ae
    ON p."Id" = ae."ProductId"
    AND ae."Name" = 'Interest accrual'
LEFT JOIN (
    SELECT
        l."AccountingEntryId",
        MAX(CASE WHEN l."Type" = 'debit' THEN l."AccountNumber" END) AS receivable_account,
        MAX(CASE WHEN l."Type" = 'credit' THEN l."AccountNumber" END) AS income_account
    FROM "cf_accountingentryledger" l
    GROUP BY l."AccountingEntryId"
) ledger
    ON ae."Id" = ledger."AccountingEntryId";
