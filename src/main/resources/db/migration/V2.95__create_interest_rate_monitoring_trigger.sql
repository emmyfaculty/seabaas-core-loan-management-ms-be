CREATE TABLE IF NOT EXISTS "cm_loan_interest_rate_changes" (
    id SERIAL PRIMARY KEY,
    loan_id uuid NOT NULL,
    old_rate DECIMAL,
    new_rate DECIMAL,
    initiatedBy character varying(100) NOT NULL,
    initiatorId uuid,
    approvedBy character varying(100),
    approverId uuid,
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

------ DEFINE TRIGGER FUNCTION

CREATE OR REPLACE FUNCTION log_interest_rate_changes() RETURNS TRIGGER AS $$
DECLARE
    field_name TEXT;
    old_rate DECIMAL;
    new_rate DECIMAL;
BEGIN
    -- Loop through each column in the row to check for changes
    FOR field_name IN 
        SELECT column_name 
        FROM information_schema.columns 
        WHERE table_name = 'loan' OR 'overdraft_contract'
        AND column_name = 'interest_rate'
    LOOP
        -- Get the old and new values of the column
        EXECUTE 'SELECT ($1).' || field_name INTO old_rate USING OLD;
        EXECUTE 'SELECT ($1).' || field_name INTO new_rate USING NEW;

        -- If the value has changed, insert a record into employees_changes
        IF old_rate IS DISTINCT FROM new_rate THEN
            INSERT INTO cm_loan_interest_rate_changes (loan_id, old_rate, new_rate, initiatedBy)
            VALUES (OLD.id, old_rate, new_rate, CURRENT_USER);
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
        WHERE tgname = 'cm_log_loan_interest_rate_changes'
    ) THEN
        CREATE TRIGGER cm_log_loan_interest_rate_changes
        AFTER UPDATE ON loan 
        FOR EACH ROW
        EXECUTE FUNCTION log_interest_rate_changes();
    END IF;
END;
$$;


DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_trigger
        WHERE tgname = 'cm_log_overdraft_contract_interest_rate_changes'
    ) THEN
        CREATE TRIGGER cm_log_overdraft_contract_interest_rate_changes
        AFTER UPDATE ON overdraft_contract 
        FOR EACH ROW
        EXECUTE FUNCTION log_interest_rate_changes();
    END IF;
END;
$$;

