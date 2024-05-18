
ALTER TABLE "charge_and_tax"
    drop column IF EXISTS approved_by;
----------------
ALTER TABLE "charge_and_tax"
    drop column IF EXISTS approved_by_id;
---------------
ALTER TABLE "charge_and_tax"
    drop column IF EXISTS approved_date;
-------------------

ALTER TABLE "charge_and_tax"
    drop column IF EXISTS loan_id;
-------------------