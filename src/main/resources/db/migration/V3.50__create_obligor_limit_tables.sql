create table if not exists "lm_customer_obligor_limit"
(
    lm_id UUID PRIMARY KEY,
    lm_customer_id VARCHAR(100) NOT NULL,
    lm_customer_category_id VARCHAR(100),
    lm_obligor_limit NUMERIC(19, 4)  NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS ix_lm_customer_obligor_limit_customer_id ON lm_customer_obligor_limit (lm_customer_id);


create table if not exists "lm_customer_group_obligor_limit"
(
    lm_id UUID PRIMARY KEY,
    lm_customer_group_id VARCHAR(100) NOT NULL,
    lm_obligor_limit NUMERIC(19, 4)  NOT NULL
);


CREATE UNIQUE INDEX IF NOT EXISTS ix_lm_customer_group_obligor_limit_customer_group_id ON lm_customer_group_obligor_limit (lm_customer_group_id);

