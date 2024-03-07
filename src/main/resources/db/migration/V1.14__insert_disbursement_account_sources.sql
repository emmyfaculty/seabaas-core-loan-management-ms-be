-- Insert account_source into the "disbursement_account_source" table
INSERT INTO "disbursement_account_source" ("account_source", "created_by", "date_created")
VALUES
    ('Customer Repayment Account', 'admin', CURRENT_TIMESTAMP),
    ('Suspense Account', 'admin', CURRENT_TIMESTAMP),
    ('Account Information of Any Other Customer', 'admin', CURRENT_TIMESTAMP);
