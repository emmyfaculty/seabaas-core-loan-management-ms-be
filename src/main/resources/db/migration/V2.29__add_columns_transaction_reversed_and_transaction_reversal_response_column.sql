

ALTER TABLE "disburse_loan_details"
   ADD column if not exists "transaction_reversal_body" jsonB;

ALTER TABLE "disburse_loan_details"
   ADD column if not exists "is_transaction_reversed" boolean;