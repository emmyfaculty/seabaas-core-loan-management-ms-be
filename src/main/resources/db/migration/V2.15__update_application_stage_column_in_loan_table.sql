update "loan" set application_stage = 'IN_REVIEW' where application_stage = 'PENDING';
update "loan" set is_request = false where application_stage = 'INITIATED';
