CREATE TABLE cyclic_schedules (
    id                      UUID PRIMARY KEY,
    plan_id                 UUID        NOT NULL REFERENCES study_plans(id) ON DELETE CASCADE,
    name                    VARCHAR(120) NOT NULL CHECK (LENGTH(TRIM(name)) > 0),
    status                  VARCHAR(20)  NOT NULL CHECK (status IN ('ATIVO', 'PAUSADO', 'ARQUIVADO')),
    start_date              DATE         NOT NULL,
    timezone                VARCHAR(64)  NOT NULL CHECK (LENGTH(TRIM(timezone)) > 0),
    available_days_mask     SMALLINT     NOT NULL CHECK (available_days_mask BETWEEN 1 AND 127),
    slots_per_day           INTEGER      NOT NULL CHECK (slots_per_day >= 1 AND slots_per_day <= 12),
    projection_horizon_days INTEGER      NOT NULL DEFAULT 28 CHECK (projection_horizon_days BETWEEN 7 AND 90),
    created_at              TIMESTAMPTZ  NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL
);

CREATE TABLE schedule_cycle_slots (
    id          UUID PRIMARY KEY,
    schedule_id UUID    NOT NULL REFERENCES cyclic_schedules(id) ON DELETE CASCADE,
    topic_id    UUID    NOT NULL REFERENCES study_topics(id) ON DELETE RESTRICT,
    slot_order  INTEGER NOT NULL CHECK (slot_order >= 0),
    CONSTRAINT uq_schedule_cycle_slots_order UNIQUE (schedule_id, slot_order)
);

CREATE TABLE schedule_slot_windows (
    id               UUID PRIMARY KEY,
    schedule_id      UUID    NOT NULL REFERENCES cyclic_schedules(id) ON DELETE CASCADE,
    slot_index       INTEGER NOT NULL CHECK (slot_index >= 0),
    start_time       TIME    NOT NULL,
    end_time         TIME    NOT NULL,
    crosses_midnight BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_schedule_slot_windows_index UNIQUE (schedule_id, slot_index),
    CONSTRAINT chk_schedule_slot_windows_time CHECK (
        (crosses_midnight = FALSE AND end_time > start_time)
        OR (crosses_midnight = TRUE AND end_time <> start_time)
    )
);

CREATE TABLE schedule_calendar_exceptions (
    id             UUID PRIMARY KEY,
    schedule_id    UUID        NOT NULL REFERENCES cyclic_schedules(id) ON DELETE CASCADE,
    exception_date DATE        NOT NULL,
    exception_type VARCHAR(16) NOT NULL CHECK (exception_type IN ('BLOCKED', 'AVAILABLE')),
    reason         VARCHAR(160),
    CONSTRAINT uq_schedule_calendar_exceptions_date UNIQUE (schedule_id, exception_date)
);

CREATE TABLE scheduled_sessions (
    id               UUID PRIMARY KEY,
    plan_id          UUID        NOT NULL REFERENCES study_plans(id) ON DELETE CASCADE,
    schedule_id      UUID        NOT NULL REFERENCES cyclic_schedules(id) ON DELETE RESTRICT,
    topic_id         UUID        NOT NULL REFERENCES study_topics(id) ON DELETE RESTRICT,
    scheduled_date   DATE        NOT NULL,
    slot_index       INTEGER     NOT NULL CHECK (slot_index >= 0),
    planned_start_at TIMESTAMPTZ NOT NULL,
    planned_end_at   TIMESTAMPTZ NOT NULL CHECK (planned_end_at > planned_start_at),
    cycle_round      INTEGER     NOT NULL CHECK (cycle_round >= 1),
    cycle_position   INTEGER     NOT NULL CHECK (cycle_position >= 0),
    is_reabsorbed    BOOLEAN     NOT NULL DEFAULT FALSE,
    reabsorbed_order INTEGER,
    status           VARCHAR(20) NOT NULL CHECK (status IN ('PENDENTE', 'CONCLUIDO', 'NAO_CONCLUIDO')),
    created_at       TIMESTAMPTZ NOT NULL,
    updated_at       TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_scheduled_sessions_schedule_status_start
    ON scheduled_sessions (schedule_id, status, planned_start_at);

CREATE INDEX idx_scheduled_sessions_date_status
    ON scheduled_sessions (scheduled_date, status, planned_start_at);

CREATE INDEX idx_scheduled_sessions_plan_start
    ON scheduled_sessions (plan_id, planned_start_at);

