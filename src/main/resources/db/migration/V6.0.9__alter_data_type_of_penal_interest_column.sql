ALTER TABLE public.lm_loan
  ALTER COLUMN lm_penal_interest DROP DEFAULT;

ALTER TABLE public.lm_loan
    ALTER COLUMN lm_penal_interest TYPE numeric(19,4)
    USING NULLIF(TRIM(lm_penal_interest), '')::numeric(19,4);

ALTER TABLE public.lm_loan
    ALTER COLUMN lm_penal_interest SET DEFAULT NULL;