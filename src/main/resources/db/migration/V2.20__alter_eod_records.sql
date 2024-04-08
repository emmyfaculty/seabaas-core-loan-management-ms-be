
ALTER TABLE "eod_record"
    drop column if exists "creared_at";

ALTER TABLE "eod_record"
    add column if not exists "created_at" timestamp with time zone;

