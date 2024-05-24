
ALTER TABLE "loan_actors"
    ADD COLUMN IF NOT EXISTS "request_id" uuid;