
ALTER TABLE "lm_performance_configuration"
    ADD COLUMN IF NOT EXISTS "lm_performance_classification" VARCHAR(100) NULL;

ALTER TABLE "lm_performance_configuration"
    DROP COLUMN "lm_performanceClassification";
