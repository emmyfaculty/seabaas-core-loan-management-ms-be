
ALTER TABLE "loan"
    DROP COLUMN IF EXISTS "equity_contribution_percent";

ALTER TABLE "loan"
    DROP COLUMN IF EXISTS "equity_contribution_amount";

ALTER TABLE "loan"
   ADD COLUMN "equity_contribution" numeric(18,2) DEFAULT 0;

