
ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_performance_category_id" UUID null;

ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_performance_category_name"  character varying(100) null;