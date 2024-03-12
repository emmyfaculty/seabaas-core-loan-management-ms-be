-- drop columns
alter table "system_events_audit"
DROP COLUMN IF EXISTS details;

alter table "system_events_audit"
DROP COLUMN IF EXISTS event_description;

     -- recreate columns
alter table "system_events_audit"
add column details text,
add column event_description varchar(500);



