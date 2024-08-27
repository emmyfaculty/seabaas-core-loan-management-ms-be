
ALTER TABLE IF EXISTS "lm_eod_accural_record" RENAME TO "lm_eod_accrual_record";


DO $$
BEGIN
    -- Check if the column 'old_column_name' exists in the 'your_table_name' table
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_name = 'lm_eod_accrual_record'
        AND column_name = 'lm_accural_date'
    ) THEN
        -- Rename the column if it exists
        EXECUTE 'ALTER TABLE lm_eod_accrual_record RENAME COLUMN IF EXISTS lm_accural_date TO lm_accrual_date';
    END IF;
END $$;
