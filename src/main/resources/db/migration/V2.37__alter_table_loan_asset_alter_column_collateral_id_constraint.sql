ALTER TABLE "loan_asset"
    ADD CONSTRAINT unique_collateral_id UNIQUE (collateral_id);
