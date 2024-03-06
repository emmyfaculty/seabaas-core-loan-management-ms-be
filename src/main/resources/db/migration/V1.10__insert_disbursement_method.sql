-- Insert frequency names into the "disbursement_method" table
INSERT INTO "disbursement_method" ("disbursement_name", "created_by", "date_created","is_disbursement_date_required")
VALUES
    ('On Approval', 'admin', CURRENT_TIMESTAMP,0),
    ('Scheduled Disbursement Date', 'admin', CURRENT_TIMESTAMP,1);
