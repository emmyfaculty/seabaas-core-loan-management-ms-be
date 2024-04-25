
ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_earn_period" varying character(10);

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_earning_type" varying character(10);

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "turnover_duration" integer;

ALTER TABLE "loan"
   ADD COLUMN IF NOT EXISTS "earnValue" numeric(18,4);