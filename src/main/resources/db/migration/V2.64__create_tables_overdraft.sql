CREATE TABLE IF NOT EXISTS overdraft_contract (
      id uuid PRIMARY KEY,
      product_id uuid NOT NULL,
      customer_id uuid NOT NULL,
      account_number character varying(255) NOT NULL,
      account_uuid uuid NOT NULL,
      max_principal_limit numeric(19, 4) NOT NULL,
      min_principal_limit numeric(19, 4),
      total_principal numeric(19, 4),
      total_accrued_interest numeric(19, 4),
      total_taxes_and_charges numeric(19, 4),
      interest_rate integer,
      status character varying(50),
      date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE IF NOT EXISTS overdraft_session (
      id uuid PRIMARY KEY,
      overdraft_id uuid NOT NULL,
      principal numeric(19, 4) NOT NULL,
      accrued_interest numeric(19, 4),
      taxes_and_charges numeric(19, 4),
      status character varying(50),
      due_date timestamp without time zone,
      date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP);

CREATE TABLE IF NOT EXISTS overdraft_tranasaction (
      id uuid PRIMARY KEY,
      overdraft_id uuid NOT NULL,
      value numeric(19, 4) NOT NULL,
      transaction_type character varying(50) NOT NULL,
      date_created timestamp without time zone DEFAULT CURRENT_TIMESTAMP);