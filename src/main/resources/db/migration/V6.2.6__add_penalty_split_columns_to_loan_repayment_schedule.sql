ALTER TABLE lm_loan_repayment_schedule
    ADD COLUMN lm_penalty_on_interest DECIMAL(65, 2) NULL,
    ADD COLUMN lm_penalty_on_principal DECIMAL(65, 2) NULL;

    ALTER TABLE lm_loan
        ADD COLUMN lm_tranche_disbursed_amount DECIMAL(65, 4) NULL;
