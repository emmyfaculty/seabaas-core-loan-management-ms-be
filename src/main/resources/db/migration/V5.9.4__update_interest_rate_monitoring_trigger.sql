CREATE TABLE IF NOT EXISTS "lm_loan_interest_rate_history" (
    lm_id BIGSERIAL PRIMARY KEY,
    lm_loan_id uuid NOT NULL,
    lm_old_rate DECIMAL,
    lm_new_rate DECIMAL,
    lm_initiated_by character varying(100) NOT NULL,
    lm_created_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

------ DEFINE TRIGGER FUNCTION

CREATE OR REPLACE FUNCTION log_loan_interest_rate_changes() RETURNS TRIGGER AS $$
DECLARE
    field_name TEXT;
    old_rate DECIMAL;
    new_rate DECIMAL;
BEGIN
    -- Loop through each column in the row to check for changes
    FOR field_name IN
        SELECT column_name
        FROM information_schema.columns
        WHERE table_name = 'lm_loan'
        AND column_name = 'lm_interest_rate'
    LOOP
        -- Get the old and new values of the column
        EXECUTE 'SELECT ($1).' || field_name INTO old_rate USING OLD;
        EXECUTE 'SELECT ($1).' || field_name INTO new_rate USING NEW;

        IF old_rate IS DISTINCT FROM new_rate THEN
            INSERT INTO lm_loan_interest_rate_history (lm_loan_id, lm_old_rate, lm_new_rate, lm_initiated_by)
            VALUES (OLD.lm_id, old_rate, new_rate, CURRENT_USER);
            NEW.lm_last_modified_by := CURRENT_USER;
        END IF;
    END LOOP;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;



CREATE OR REPLACE FUNCTION log_overdraft_interest_rate_changes() RETURNS TRIGGER AS $$
DECLARE
    field_name TEXT;
    old_rate DECIMAL;
    new_rate DECIMAL;
BEGIN
    -- Loop through each column in the row to check for changes
    FOR field_name IN
        SELECT column_name
        FROM information_schema.columns
        WHERE table_name = 'lm_overdraft_contract'
        AND column_name = 'lm_interest_rate'
    LOOP
        -- Get the old and new values of the column
        EXECUTE 'SELECT ($1).' || field_name INTO old_rate USING OLD;
        EXECUTE 'SELECT ($1).' || field_name INTO new_rate USING NEW;

        -- If the value has changed, insert a record into employees_changes
        IF old_rate IS DISTINCT FROM new_rate THEN
            INSERT INTO lm_loan_interest_rate_history (lm_loan_id, lm_old_rate, lm_new_rate, lm_initiated_by)
            VALUES (OLD.lm_id, old_rate, new_rate, CURRENT_USER);
             NEW.lm_approved_by_name := CURRENT_USER;
        END IF;
    END LOOP;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

----------- CREATE TRIGGERS

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_trigger
        WHERE tgname = 'lm_log_loan_interest_rate_changes'
    ) THEN
        CREATE TRIGGER lm_log_loan_interest_rate_changes
        AFTER UPDATE ON lm_loan
        FOR EACH ROW
        EXECUTE FUNCTION log_loan_interest_rate_changes();
    END IF;
END;
$$;


DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_trigger
        WHERE tgname = 'lm_log_overdraft_contract_interest_rate_changes'
    ) THEN
        CREATE TRIGGER lm_log_overdraft_contract_interest_rate_changes
        AFTER UPDATE ON lm_overdraft_contract
        FOR EACH ROW
        EXECUTE FUNCTION log_overdraft_interest_rate_changes();
    END IF;
END;
$$;


CREATE INDEX IF NOT EXISTS idx_lm_loan_interest_rate_history_loan_id ON lm_loan_interest_rate_history (lm_loan_id);
