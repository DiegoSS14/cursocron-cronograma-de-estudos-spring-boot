ALTER TABLE study_execution_logs
    DROP CONSTRAINT IF EXISTS study_execution_logs_reschedule_strategy_check;

ALTER TABLE study_execution_logs
    ADD CONSTRAINT study_execution_logs_reschedule_strategy_check
        CHECK (reschedule_strategy IN ('PUSH_QUEUE', 'REABSORB_CIRCULAR', 'KEEP_AS_IS', 'MOVE_NEXT_DAY_CUSTOM_TIME'));
