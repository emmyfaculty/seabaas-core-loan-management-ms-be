-- Add missing creator ID column to bulk loan summary table
ALTER TABLE lm_bulk_loan_booking
ADD COLUMN IF NOT EXISTS lm_created_by_id UUID;

COMMENT ON COLUMN lm_bulk_loan_booking.lm_created_by_id IS 'UUID of the user who created the bulk loan summary';
