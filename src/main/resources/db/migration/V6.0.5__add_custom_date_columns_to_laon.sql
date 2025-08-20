ALTER TABLE "lm_loan"  ADD COLUMN lm_is_slab BOOLEAN NOT NULL DEFAULT false,
ALTER TABLE "lm_loan" ADD COLUMN lm_custom_date_range JSONB DEFAULT NULL;

ALTER TABLE "lm_loan_management_request"  ADD COLUMN lm_is_slab BOOLEAN  NULL DEFAULT false,
ALTER TABLE "lm_loan_management_request" ADD COLUMN lm_custom_date_range JSONB DEFAULT NULL;