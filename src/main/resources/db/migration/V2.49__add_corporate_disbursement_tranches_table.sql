
CREATE TABLE IF NOT EXISTS corporate_disbursement_tranches (
    id                        UUID PRIMARY KEY,
    loan_id                   UUID NOT NULL REFERENCES corporate_loans ON DELETE CASCADE,
    disbursed_date             TIMESTAMP,
    created_by_id             UUID NOT NULL,
    created_by                VARCHAR(50) NOT NULL,
    date_created              TIMESTAMP NOT NULL,
    last_modified_by_id       UUID,
    last_modified_by          VARCHAR(50),
    last_modified_date        TIMESTAMP,
    deleted_date              TIMESTAMP,
    deleted_by_id             UUID,
    delete_by                 VARCHAR(100),
    journal_request_body      JSONB,
    percent                   DOUBLE DEFAULT 0.00,
    scheduled_disbursement_date  DATE,
    journal_response_body     JSONB,
    is_disbursement_success   BOOLEAN DEFAULT FALSE,
    transaction_reversal_body JSONB,
    is_transaction_reversed   BOOLEAN
    );

CREATE INDEX IF NOT EXISTS "IX_CorporateDisbursementTranches_LoanId"
    ON corporate_disbursement_tranches (loan_id);