
ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_earn_period" character(10);

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_earning_type" character(10);

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_duration" integer;

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "earn_value" numeric(18,4);