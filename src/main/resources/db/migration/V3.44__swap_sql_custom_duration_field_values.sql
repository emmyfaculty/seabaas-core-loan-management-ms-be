-- This script swaps fields on the loan table where customDurationPeriod and customTenor values have been wrongly placed


-- update loan table
CREATE TEMP TABLE temp_swap_table AS
SELECT lm_id, lm_custom_tenor, lm_custom_tenor_duration
FROM lm_loan
WHERE lm_custom_tenor_duration IN ('WEEKS', 'MONTHS', 'QUARTERS', 'YEARS');

-- Update the original table to swap the values
UPDATE lm_loan AS lm
SET
    lm_custom_tenor = lm.lm_custom_tenor_duration,
    lm_custom_tenor_duration = lm.lm_custom_tenor
FROM temp_swap_table AS ts
WHERE
    lm.lm_id = ts.lm_id;

-- Drop the temporary table after use
DROP TABLE temp_swap_table;

-- update loan management table
CREATE TEMP TABLE temp_swap_table2 AS
SELECT lm_id, lm_custom_tenor, lm_custom_tenor_duration
FROM lm_loan_management_request
WHERE lm_custom_tenor_duration IN ('WEEKS', 'MONTHS', 'QUARTERS', 'YEARS');

-- Update the original table to swap the values
UPDATE lm_loan_management_request AS lm2
SET
    lm_custom_tenor = lm2.lm_custom_tenor_duration,
    lm_custom_tenor_duration = lm2.lm_custom_tenor
FROM temp_swap_table2 AS ts2
WHERE
    lm2.lm_id = ts2.lm_id;

-- Drop the temporary table after use
DROP TABLE temp_swap_table2;