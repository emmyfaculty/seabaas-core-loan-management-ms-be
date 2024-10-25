CREATE TABLE if not exists lm_consumed_portfolio (
    lm_id uuid PRIMARY KEY,
    lm_product_id UUID  NOT NULL,
    lm_consumed_value NUMERIC(19, 4) NOT NULL,
    lm_computation_date TIMESTAMP
);

-- Create an index on product_id
CREATE INDEX if not exists idx_product_id ON lm_consumed_portfolio(lm_product_id);
