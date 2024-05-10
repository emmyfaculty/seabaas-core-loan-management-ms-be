ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS loan_type_name character varying(200);

ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS loan_type_id uuid;
