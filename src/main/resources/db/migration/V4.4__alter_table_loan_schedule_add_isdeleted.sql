   ALTER TABLE "lm_loan_repayment_schedule"
          ADD COLUMN IF NOT EXISTS "lm_is_deleted" boolean NOT NULL DEFAULT FALSE;