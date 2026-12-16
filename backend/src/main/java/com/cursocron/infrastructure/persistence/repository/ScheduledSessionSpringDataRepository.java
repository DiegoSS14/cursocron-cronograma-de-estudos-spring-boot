package com.cursocron.infrastructure.persistence.repository;

import com.cursocron.domain.model.SessionStatus;
import com.cursocron.infrastructure.persistence.entity.ScheduledSessionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduledSessionSpringDataRepository extends JpaRepository<ScheduledSessionJpaEntity, UUID> {

    List<ScheduledSessionJpaEntity> findByScheduleIdOrderByScheduledDateAscSlotIndexAscPlannedStartAtAsc(UUID scheduleId);

    List<ScheduledSessionJpaEntity> findByScheduledDateBetweenOrderByPlannedStartAtAscSlotIndexAscIdAsc(
            LocalDate fromDate,
            LocalDate toDate
    );

    List<ScheduledSessionJpaEntity> findByPlanIdAndScheduledDateBetweenOrderByPlannedStartAtAscSlotIndexAscIdAsc(
            UUID planId,
            LocalDate fromDate,
            LocalDate toDate
    );

    List<ScheduledSessionJpaEntity> findByScheduleIdAndScheduledDateBetweenOrderByPlannedStartAtAscSlotIndexAscIdAsc(
            UUID scheduleId,
            LocalDate fromDate,
            LocalDate toDate
    );

    List<ScheduledSessionJpaEntity> findByPlanIdAndScheduleIdAndScheduledDateBetweenOrderByPlannedStartAtAscSlotIndexAscIdAsc(
            UUID planId,
            UUID scheduleId,
            LocalDate fromDate,
            LocalDate toDate
    );

    @Query("""
            SELECT s FROM ScheduledSessionJpaEntity s
            WHERE s.plannedStartAt < :windowEnd
              AND s.plannedEndAt > :windowStart
            ORDER BY s.plannedStartAt ASC, s.slotIndex ASC, s.id ASC
            """)
    List<ScheduledSessionJpaEntity> findOverlappingWindow(
            @Param("windowStart") OffsetDateTime windowStart,
            @Param("windowEnd") OffsetDateTime windowEnd
    );

    List<ScheduledSessionJpaEntity> findByScheduleIdInAndStatusAndScheduledDateLessThanOrderByScheduledDateAscPlannedStartAtAscSlotIndexAscIdAsc(
            Collection<UUID> scheduleIds,
            SessionStatus status,
            LocalDate referenceDate
    );

    Optional<ScheduledSessionJpaEntity> findFirstByScheduleIdInAndStatusAndScheduledDateGreaterThanOrderByPlannedStartAtAscSlotIndexAscIdAsc(
            Collection<UUID> scheduleIds,
            SessionStatus status,
            LocalDate referenceDate
    );

    @Query("SELECT MAX(s.scheduledDate) FROM ScheduledSessionJpaEntity s WHERE s.scheduleId = :scheduleId")
    Optional<LocalDate> findMaxScheduledDateByScheduleId(@Param("scheduleId") UUID scheduleId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM ScheduledSessionJpaEntity s
            WHERE s.scheduleId = :scheduleId
              AND s.status = :status
              AND s.scheduledDate >= :fromDate
            """)
    void deleteByScheduleIdAndStatusAndScheduledDateGreaterThanEqual(
            @Param("scheduleId") UUID scheduleId,
            @Param("status") SessionStatus status,
            @Param("fromDate") LocalDate fromDate
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM ScheduledSessionJpaEntity s
            WHERE s.scheduleId = :scheduleId
              AND s.status = :status
              AND s.scheduledDate > :maxDateInclusive
            """)
    void deleteByScheduleIdAndStatusAndScheduledDateGreaterThan(
            @Param("scheduleId") UUID scheduleId,
            @Param("status") SessionStatus status,
            @Param("maxDateInclusive") LocalDate maxDateInclusive
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM ScheduledSessionJpaEntity s
            WHERE s.scheduleId = :scheduleId
              AND s.status = :status
              AND s.id IN :ids
            """)
    void deleteByScheduleIdAndStatusAndIdIn(
            @Param("scheduleId") UUID scheduleId,
            @Param("status") SessionStatus status,
            @Param("ids") Collection<UUID> ids
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ScheduledSessionJpaEntity s WHERE s.scheduleId = :scheduleId")
    void deleteByScheduleId(@Param("scheduleId") UUID scheduleId);
}
