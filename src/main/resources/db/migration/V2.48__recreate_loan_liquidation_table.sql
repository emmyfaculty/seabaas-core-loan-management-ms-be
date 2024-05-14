CREATE TABLE IF NOT EXISTS "loan_liquidation" (
    id UUID PRIMARY KEY,
    liquidation_event VARCHAR(50),
    principal DECIMAL(19, 2),
    interest DECIMAL(19, 2),
    fee DECIMAL(19, 2),
    penalty DECIMAL(19, 2),
    total_paid_fees DECIMAL(19, 2),
    total_paid_interest DECIMAL(19, 2),
    total_paid_principal DECIMAL(19, 2),
    total_paid_penalty DECIMAL(19, 2),
    liquidation_status VARCHAR(50),
    created_by VARCHAR(255),
    created_by_user_id UUID,
    approved_by VARCHAR(255),
    approved_by_user_id UUID,
    date_created TIMESTAMP,
    date_approved TIMESTAMP,
    loan_id UUID
);

