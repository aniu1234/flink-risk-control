-- Safe only before R1 experiment data becomes part of an accepted audit record.
-- Export required evaluation facts before rollback; production DecisionFact is unaffected.
DROP TABLE IF EXISTS `evaluation_fact`;
DROP TABLE IF EXISTS `experiment_run`;
DROP TABLE IF EXISTS `evaluation_dataset`;
