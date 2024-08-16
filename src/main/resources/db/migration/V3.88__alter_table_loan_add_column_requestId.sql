
ALTER TABLE "lm_loan"
    ADD COLUMN IF NOT EXISTS "lm_request_id" UUID;