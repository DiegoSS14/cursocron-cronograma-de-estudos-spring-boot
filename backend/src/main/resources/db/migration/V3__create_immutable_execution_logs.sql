CREATE TABLE study_execution_logs (
    id                     UUID PRIMARY KEY,
    plan_id                UUID         NOT NULL REFERENCES study_plans(id) ON DELETE RESTRICT,
    schedule_id            UUID         NULL REFERENCES cyclic_schedules(id) ON DELETE RESTRICT,
    scheduled_session_id   UUID         NULL UNIQUE REFERENCES scheduled_sessions(id) ON DELETE RESTRICT,
    topic_id               UUID         NOT NULL REFERENCES study_topics(id) ON DELETE RESTRICT,
    topic_subject_snapshot VARCHAR(120) NOT NULL,
    topic_title_snapshot   VARCHAR(240) NOT NULL,
    topic_block_snapshot   VARCHAR(20)  NOT NULL CHECK (topic_block_snapshot IN ('PRINCIPAL', 'BAIXO_RISCO')),
    schedule_name_snapshot VARCHAR(120) NULL,
    execution_source       VARCHAR(24)  NOT NULL CHECK (execution_source IN ('SCHEDULED_SESSION', 'PUNCTUAL_STUDY')),
    planned_start_at       TIMESTAMPTZ  NULL,
    planned_end_at         TIMESTAMPTZ  NULL,
    actual_start_at        TIMESTAMPTZ  NULL,
    actual_end_at          TIMESTAMPTZ  NULL,
    recorded_at            TIMESTAMPTZ  NOT NULL,
    outcome                VARCHAR(20)  NOT NULL CHECK (outcome IN ('CONCLUIDO', 'NAO_CONCLUIDO')),
    questions_done         INTEGER      NOT NULL CHECK (questions_done >= 0),
    questions_correct      INTEGER      NOT NULL CHECK (questions_correct >= 0 AND questions_correct <= questions_done),
    reschedule_strategy    VARCHAR(24)  NULL CHECK (reschedule_strategy IN ('PUSH_QUEUE', 'REABSORB_CIRCULAR', 'KEEP_AS_IS')),
    resulting_topic_status VARCHAR(20)  NOT NULL CHECK (resulting_topic_status IN ('NAO_INICIADO', 'EM_ANDAMENTO', 'DOMINADO')),

    CONSTRAINT chk_execution_log_outcome_consistency CHECK (
        (
            outcome = 'CONCLUIDO'
            AND reschedule_strategy IS NULL
            AND actual_start_at IS NOT NULL
            AND actual_end_at IS NOT NULL
            AND actual_end_at > actual_start_at
        )
        OR (
            outcome = 'NAO_CONCLUIDO'
            AND reschedule_strategy IS NOT NULL
            AND questions_done = 0
            AND questions_correct = 0
        )
    ),
    CONSTRAINT chk_execution_log_source_consistency CHECK (
        (
            execution_source = 'SCHEDULED_SESSION'
            AND schedule_id IS NOT NULL
            AND scheduled_session_id IS NOT NULL
            AND planned_start_at IS NOT NULL
            AND planned_end_at IS NOT NULL
        )
        OR (
            execution_source = 'PUNCTUAL_STUDY'
            AND outcome = 'CONCLUIDO'
            AND scheduled_session_id IS NULL
        )
    )
);

CREATE INDEX idx_exec_log_plan_topic_outcome
    ON study_execution_logs (plan_id, topic_id, outcome);

CREATE INDEX idx_exec_log_plan_recorded
    ON study_execution_logs (plan_id, recorded_at DESC);

CREATE INDEX idx_exec_log_topic_recorded
    ON study_execution_logs (topic_id, recorded_at DESC);

CREATE OR REPLACE FUNCTION prevent_execution_log_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'study_execution_logs is append-only; UPDATE and DELETE operations are prohibited'
        USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_prevent_execution_log_mutation
    BEFORE UPDATE OR DELETE ON study_execution_logs
    FOR EACH ROW
    EXECUTE FUNCTION prevent_execution_log_mutation();

