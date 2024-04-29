
ALTER TABLE "loan"
    DROP COLUMN IF EXISTS "turnover_duration";

ALTER TABLE "loan"
    DROP COLUMN IF EXISTS "earn_value";

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_duration" integer NULL;

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "earn_value" numeric(18,4) NULL;


