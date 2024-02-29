-- Insert frequency names into the "installment_frequency" table
INSERT INTO "installment_frequency" ("frequency_name", "created_by", "date_created")
VALUES
    ('weekly', 'admin', CURRENT_TIMESTAMP),
    ('monthly', 'admin', CURRENT_TIMESTAMP),
    ('quarterly', 'admin', CURRENT_TIMESTAMP),
    ('yearly', 'admin', CURRENT_TIMESTAMP),
    ('bi-annually', 'admin', CURRENT_TIMESTAMP),
    ('annually', 'admin', CURRENT_TIMESTAMP);
