DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'time_unit') THEN

        CREATE TYPE time_unit AS ENUM ('HOURS', 'DAYS', 'WEEKS', 'MONTHS', 'QUARTERS', 'YEARS');

    END IF;
END $$;

ALTER TABLE lm_loan
    ALTER COLUMN lm_custom_tenor_duration SET DATA TYPE time_unit USING lm_custom_tenor_duration::time_unit;

ALTER TABLE lm_loan
    ALTER COLUMN lm_tenor_period SET DATA TYPE time_unit USING lm_tenor_period::time_unit;

ALTER TABLE lm_loan
    ALTER COLUMN lm_grace_period SET DATA TYPE time_unit USING lm_grace_period::time_unit;


ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_custom_tenor_duration SET DATA TYPE time_unit USING lm_custom_tenor_duration::time_unit;

ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_tenor_period SET DATA TYPE time_unit USING lm_tenor_period::time_unit;

ALTER TABLE lm_loan_management_request
    ALTER COLUMN lm_grace_period SET DATA TYPE time_unit USING lm_grace_period::time_unit;


ALTER TABLE lm_overdraft_contract
    ALTER COLUMN lm_due_date_duration SET DATA TYPE time_unit USING lm_due_date_duration::time_unit;
