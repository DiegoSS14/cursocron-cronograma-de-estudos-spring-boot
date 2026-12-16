-- V4: Data Fim do Cronograma (end_date) e Slots Integrados por Dia da Semana (schedule_day_slots)

-- 1. Create schedule_day_slots table replacing schedule_slot_windows + schedule_cycle_slots
CREATE TABLE schedule_day_slots (
    id               UUID     PRIMARY KEY,
    schedule_id      UUID     NOT NULL REFERENCES cyclic_schedules(id) ON DELETE CASCADE,
    day_of_week      SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    position         INTEGER  NOT NULL CHECK (position >= 0),
    start_time       TIME     NOT NULL,
    end_time         TIME     NOT NULL,
    crosses_midnight BOOLEAN  NOT NULL DEFAULT FALSE,
    topic_id         UUID     NOT NULL REFERENCES study_topics(id) ON DELETE RESTRICT,
    CONSTRAINT uq_schedule_day_slots_day_pos UNIQUE (schedule_id, day_of_week, position),
    CONSTRAINT chk_schedule_day_slots_time CHECK (
        (crosses_midnight = FALSE AND end_time > start_time)
        OR (crosses_midnight = TRUE AND end_time <> start_time)
    )
);

CREATE INDEX idx_schedule_day_slots_schedule_day_pos
    ON schedule_day_slots (schedule_id, day_of_week, position);

-- 2. Add end_date to cyclic_schedules and populate from existing schedules (clamped to start_date + 1 year)
ALTER TABLE cyclic_schedules
    ADD COLUMN end_date DATE;

UPDATE cyclic_schedules cs
SET end_date = LEAST(
    GREATEST(
        cs.start_date + cs.projection_horizon_days,
        COALESCE(
            (SELECT MAX(ss.scheduled_date) FROM scheduled_sessions ss WHERE ss.schedule_id = cs.id),
            cs.start_date + cs.projection_horizon_days
        )
    ),
    (cs.start_date + INTERVAL '1 year')::date
);

ALTER TABLE cyclic_schedules
    ALTER COLUMN end_date SET NOT NULL,
    ADD CONSTRAINT chk_cyclic_schedules_end_date CHECK (end_date >= start_date);

-- 3. Add source_day_of_week to schedule_calendar_exceptions
ALTER TABLE schedule_calendar_exceptions
    ADD COLUMN source_day_of_week SMALLINT NULL
    CONSTRAINT chk_schedule_calendar_exceptions_source_dow
        CHECK (source_day_of_week IS NULL OR (source_day_of_week BETWEEN 1 AND 7));

-- 4. Delete PENDENTE sessions strictly after end_date BEFORE resolving nearest_pending
--    so phantom lazy-projected sessions beyond end_date never pollute weekday topic assignment
--    (100% preserving CONCLUIDO / NAO_CONCLUIDO and study_execution_logs)
DELETE FROM scheduled_sessions ss
USING cyclic_schedules cs
WHERE ss.schedule_id = cs.id
  AND ss.status = 'PENDENTE'
  AND ss.scheduled_date > cs.end_date;

-- 5. Migrate legacy available_days_mask x schedule_slot_windows into schedule_day_slots
--    Primary topic source: nearest PENDENTE session (within end_date) to CURRENT_DATE matching (schedule_id, ISO day_of_week, slot_index)
--    Fallback topic source: schedule_cycle_slots[k mod n] ordered by (day_of_week, slot_index)
WITH nearest_pending AS (
    SELECT DISTINCT ON (ss.schedule_id, EXTRACT(ISODOW FROM ss.scheduled_date)::smallint, ss.slot_index)
        ss.schedule_id,
        EXTRACT(ISODOW FROM ss.scheduled_date)::smallint AS day_of_week,
        ss.slot_index,
        ss.topic_id
    FROM scheduled_sessions ss
    JOIN cyclic_schedules cs ON cs.id = ss.schedule_id
    WHERE ss.status = 'PENDENTE'
      AND ss.scheduled_date <= cs.end_date
    ORDER BY
        ss.schedule_id,
        EXTRACT(ISODOW FROM ss.scheduled_date)::smallint,
        ss.slot_index,
        ABS(ss.scheduled_date - CURRENT_DATE) ASC,
        CASE WHEN ss.scheduled_date >= CURRENT_DATE THEN 0 ELSE 1 END ASC,
        ss.scheduled_date ASC
),
indexed_cycle_slots AS (
    SELECT
        scs.schedule_id,
        scs.topic_id,
        (ROW_NUMBER() OVER (PARTITION BY scs.schedule_id ORDER BY scs.slot_order ASC) - 1)::integer AS cycle_idx,
        COUNT(*) OVER (PARTITION BY scs.schedule_id)::integer AS cycle_count
    FROM schedule_cycle_slots scs
),
candidate_day_windows AS (
    SELECT
        cs.id AS schedule_id,
        d.dow::smallint AS day_of_week,
        sw.slot_index AS orig_slot_index,
        (ROW_NUMBER() OVER (PARTITION BY cs.id, d.dow ORDER BY sw.slot_index ASC) - 1)::integer AS position,
        (ROW_NUMBER() OVER (PARTITION BY cs.id ORDER BY d.dow ASC, sw.slot_index ASC) - 1)::integer AS global_idx,
        sw.start_time,
        sw.end_time,
        sw.crosses_midnight
    FROM cyclic_schedules cs
    CROSS JOIN generate_series(1, 7) AS d(dow)
    JOIN schedule_slot_windows sw ON sw.schedule_id = cs.id
    WHERE (cs.available_days_mask & (1 << (d.dow - 1))) <> 0
),
resolved_slots AS (
    SELECT
        cdw.schedule_id,
        cdw.day_of_week,
        cdw.position,
        cdw.start_time,
        cdw.end_time,
        cdw.crosses_midnight,
        COALESCE(np.topic_id, ics.topic_id) AS topic_id
    FROM candidate_day_windows cdw
    LEFT JOIN nearest_pending np
        ON np.schedule_id = cdw.schedule_id
       AND np.day_of_week = cdw.day_of_week
       AND np.slot_index = cdw.orig_slot_index
    LEFT JOIN indexed_cycle_slots ics
        ON ics.schedule_id = cdw.schedule_id
       AND ics.cycle_count > 0
       AND ics.cycle_idx = (cdw.global_idx % ics.cycle_count)
)
INSERT INTO schedule_day_slots (
    id,
    schedule_id,
    day_of_week,
    position,
    start_time,
    end_time,
    crosses_midnight,
    topic_id
)
SELECT
    gen_random_uuid(),
    rs.schedule_id,
    rs.day_of_week,
    rs.position,
    rs.start_time,
    rs.end_time,
    rs.crosses_midnight,
    rs.topic_id
FROM resolved_slots rs
WHERE rs.topic_id IS NOT NULL;

-- Backfill source_day_of_week for legacy AVAILABLE exceptions falling on unconfigured weekdays
UPDATE schedule_calendar_exceptions ce
SET source_day_of_week = (
    SELECT MIN(sds.day_of_week)
    FROM schedule_day_slots sds
    WHERE sds.schedule_id = ce.schedule_id
)
WHERE ce.exception_type = 'AVAILABLE'
  AND ce.source_day_of_week IS NULL
  AND NOT EXISTS (
      SELECT 1
      FROM schedule_day_slots sds
      WHERE sds.schedule_id = ce.schedule_id
        AND sds.day_of_week = EXTRACT(ISODOW FROM ce.exception_date)::smallint
  )
  AND EXISTS (
      SELECT 1
      FROM schedule_day_slots sds
      WHERE sds.schedule_id = ce.schedule_id
  );

-- 6. Drop legacy tables and columns
DROP TABLE schedule_cycle_slots;
DROP TABLE schedule_slot_windows;

ALTER TABLE cyclic_schedules
    DROP COLUMN available_days_mask,
    DROP COLUMN slots_per_day,
    DROP COLUMN projection_horizon_days;
