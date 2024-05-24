ALTER TABLE "loan_liquidation"
    RENAME COLUMN "interest" TO "accrued_interest";

ALTER TABLE "loan_liquidation"
    RENAME COLUMN "fee" TO "accrued_fee";

ALTER TABLE "loan_liquidation"
    RENAME COLUMN "penalty" TO "accrued_penalty";

ALTER TABLE "loan_liquidation"
    RENAME COLUMN "approved_by" TO "reviewed_by";

ALTER TABLE "loan_liquidation"
    RENAME COLUMN "approved_by_user_id" TO "reviewed_by_user_id";

ALTER TABLE "loan_liquidation"
    RENAME COLUMN "date_approved" TO "date_reviewed";

ALTER TABLE "loan_liquidation"
    ADD COLUMN outstanding_principal numeric(19, 4) NOT NULL;

ALTER TABLE "loan_liquidation"
    ADD COLUMN prepayment_amount numeric(19, 4) NOT NULL;