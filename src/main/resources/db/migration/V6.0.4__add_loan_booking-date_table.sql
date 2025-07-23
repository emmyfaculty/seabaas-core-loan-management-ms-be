ALTER TABLE "lm_loan" ADD COLUMN lm_booking_date timestamp without time zone DEFAULT NULL;
ALTER TABLE "lm_loan_management_request" ADD COLUMN lm_booking_date timestamp without time zone DEFAULT NULL;