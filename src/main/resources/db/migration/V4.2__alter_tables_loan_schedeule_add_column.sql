   ALTER TABLE "lm_loan_repayment_schedule"
          ADD COLUMN IF NOT EXISTS "lm_schedule_start_date" timestamp without time zone;