
ALTER TABLE "lm_charge_value"
 DROP COLUMN "lm_charge_type_array";

ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_charge_amount" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_charge_interval" boolean;
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_charge_interval_value" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_minimum_transaction_value" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_maximum_transaction_value" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_compare_charge_percentage_value" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_compare_charge_currency_value" numeric(18,3);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_charge_amount_type" character varying(100);
ALTER TABLE "lm_charge_value"
    ADD COLUMN IF NOT EXISTS "lm_compare_charge_parameter" character varying(20);