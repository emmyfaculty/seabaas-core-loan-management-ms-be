ALTER TABLE "loan_asset"
    ALTER COLUMN loan_id DROP NOT NULL;

ALTER TABLE "system_events_audit"
    ALTER COLUMN loan_id DROP NOT NULL;

ALTER TABLE "loan_asset"
    ADD COLUMN collateral_Id UUID;

