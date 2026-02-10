-- Add soft delete columns to bulk loan upload summary table
ALTER TABLE lm_bulk_loan_booking
ADD COLUMN lm_is_deleted BOOLEAN DEFAULT FALSE,
ADD COLUMN lm_deleted_date TIMESTAMP WITHOUT TIME ZONE,
ADD COLUMN lm_deleted_by_id UUID DEFAULT null,
ADD COLUMN lm_deleted_by VARCHAR(255);

-- Add comments explaining the columns
COMMENT ON COLUMN lm_bulk_loan_booking.lm_is_deleted IS 'Soft delete flag - true if the summary has been deleted';
COMMENT ON COLUMN lm_bulk_loan_booking.lm_deleted_date IS 'Timestamp when the summary was deleted';
COMMENT ON COLUMN lm_bulk_loan_booking.lm_deleted_by_id IS 'UUID of the user who deleted the summary';
COMMENT ON COLUMN lm_bulk_loan_booking.lm_deleted_by IS 'Full name of the user who deleted the summary';
