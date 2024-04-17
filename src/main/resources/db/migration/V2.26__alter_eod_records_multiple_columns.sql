-- ALTER TABLE add column journal_request_body

ALTER TABLE "eod_record"
    add column "data_dump" TEXT NULL;

-- ALTER TABLE add column journal_response_body
ALTER TABLE "eod_record"
    add column "status" VARCHAR(50) NULL;

-- ALTER TABLE add column is_disbursement_success
ALTER TABLE "eod_record"
    add column "message" VARCHAR(250) NULL;
