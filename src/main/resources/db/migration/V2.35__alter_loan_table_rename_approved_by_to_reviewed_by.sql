ALTER TABLE "loan"
    RENAME COLUMN "approved_by" TO "reviewed_by";

ALTER TABLE "loan"
    RENAME COLUMN "approved_by_id" TO "reviewed_by_id";

ALTER TABLE "loan"
    RENAME COLUMN "approved_date" TO "reviewed_date";

ALTER TABLE "loan"
    RENAME COLUMN "approver_branch" TO "reviewer_branch";

ALTER TABLE "loan"
    RENAME COLUMN "approver_comment" TO "reviewer_comment";
ALTER TABLE "loan"
    RENAME COLUMN "approver" TO "reviewer";