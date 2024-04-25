
ALTER TABLE "loan"
    DROP COLUMN IF EXISTS "equity_contribution";

ALTER TABLE "loan"
   ADD COLUMN "equity_contribution_percent" numeric(18,2) DEFAULT 0.00;

ALTER TABLE "loan"
   ADD COLUMN "equity_contribution_amount" numeric(18,4) DEFAULT 0.0000;

ALTER TABLE "loan"
   ADD COLUMN "is_equity_req" boolean DEFAULT false NOT NULL;
