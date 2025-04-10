CREATE TABLE IF NOT EXISTS lm_over_payment_schedule (
    lm_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lm_schedule_id UUID NOT NULL,
    lm_loan_id UUID NOT NULL,
    lm_total_amount NUMERIC(19, 2) NOT NULL,
    lm_total_amount_paid NUMERIC(19, 2) NOT NULL,
    lm_payment_status VARCHAR(255) DEFAULT NULL,
    lm_created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now()
);