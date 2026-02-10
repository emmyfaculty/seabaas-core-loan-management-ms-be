-- Add product code column to bulk loan request table
ALTER TABLE lm_bulk_loan_booking_management_request
ADD COLUMN lm_product_code VARCHAR(100);