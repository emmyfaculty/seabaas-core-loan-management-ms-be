
   ALTER TABLE "lm_loan_management_request"
       ADD COLUMN IF NOT EXISTS "lm_is_apply_default_product_fees" BOOLEAN DEFAULT FALSE;

   ALTER TABLE "lm_loan"
          ADD COLUMN IF NOT EXISTS "lm_is_apply_default_product_fees" BOOLEAN DEFAULT FALSE;