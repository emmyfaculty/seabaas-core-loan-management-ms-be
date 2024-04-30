ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS custom_start_date timestamp without time zone;

ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS custom_tenor character varying(50);

ALTER TABLE "loan"
    ADD COLUMN IF NOT EXISTS custom_tenor_duration character varying(50);
