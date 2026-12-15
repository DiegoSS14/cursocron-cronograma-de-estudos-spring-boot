package com.cursocron.application.usecase;

import com.cursocron.application.port.CyclicScheduleRepositoryPort;
import com.cursocron.application.port.ScheduledSessionRepositoryPort;
import com.cursocron.application.port.StudyExecutionLogRepositoryPort;
import com.cursocron.application.port.StudyExecutionLogRepositoryPort.TopicQuestionAggregate;
import com.cursocron.application.port.StudyPlanRepositoryPort;
import com.cursocron.application.port.StudyTopicRepositoryPort;
import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.exception.HistoricalDataProtectedException;
import com.cursocron.domain.exception.ResourceNotFoundException;
import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.CyclicSchedule;
import com.cursocron.domain.model.CyclicSchedule.CycleSlot;
import com.cursocron.domain.model.ScheduleCalendarException;
import com.cursocron.domain.model.ScheduleSlotWindow;
import com.cursocron.domain.model.ScheduleStatus;
import com.cursocron.domain.model.ScheduledSession;
import com.cursocron.domain.model.StudyExecutionLog;
import com.cursocron.domain.model.StudyPlan;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.schedule.CyclicScheduleEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CyclicScheduleManagementService {

    private static final int DEFAULT_PROJECTION_HORIZON_DAYS = 28;
    private static final long MAX_SESSION_QUERY_DAYS = 366;
    private static final int DEFAULT_RECENT_EXECUTIONS_LIMIT = 3;

    public record SlotWindowInput(
            int slotIndex,
            LocalTime startTime,
            LocalTime endTime,
            boolean crossesMidnight
    ) {}

    public record CalendarExceptionInput(
            LocalDate exceptionDate,
            CalendarExceptionType exceptionType,
            String reason
    ) {}

    public record CreateScheduleCommand(
            UUID planId,
            String name,
            LocalDate startDate,
            String timezone,
            Set<DayOfWeek> availableDaysOfWeek,
            int slotsPerDay,
            List<SlotWindowInput> slotWindows,
            List<UUID> cycleTopicIds,
            List<CalendarExceptionInput> calendarExceptions,
            Integer projectionHorizonDays
    ) {}

    public record UpdateScheduleCommand(
            String name,
            LocalDate startDate,
            String timezone,
            Set<DayOfWeek> availableDaysOfWeek,
            int slotsPerDay,
            List<SlotWindowInput> slotWindows,
            List<UUID> cycleTopicIds,
            List<CalendarExceptionInput> calendarExceptions,
            Integer projectionHorizonDays,
            LocalDate referenceDate
    ) {}

    public record ScheduleSummaryView(
            CyclicSchedule schedule,
            String planTitle,
            int activeSlotsCount
    ) {}

    public record CycleSlotDetailView(
            int slotOrder,
            StudyTopic topic,
            boolean eligibleForProjection
    ) {}

    public record ScheduleDetailView(
            CyclicSchedule schedule,
            String planTitle,
            int activeSlotsCount,
            List<CycleSlotDetailView> cycleSlots
    ) {}

    public record ScheduledSessionView(
            ScheduledSession session,
            String scheduleName,
            StudyTopic topic,
            int topicQuestionsDone,
            int topicQuestionsCorrect,
            BigDecimal topicAccuracyPercent,
            boolean hasTimeConflict,
            List<UUID> conflictingSessionIds,
            List<StudyExecutionLog> recentExecutions
    ) {}

    private final StudyPlanRepositoryPort planRepository;
    private final StudyTopicRepositoryPort topicRepository;
    private final CyclicScheduleRepositoryPort scheduleRepository;
    private final ScheduledSessionRepositoryPort sessionRepository;
    private final StudyExecutionLogRepositoryPort executionLogRepository;
    private final PlanKpiQueryService planKpiQueryService;
    private final CyclicScheduleEngine scheduleEngine;
    private final Clock clock;

    public CyclicScheduleManagementService(
            StudyPlanRepositoryPort planRepository,
            StudyTopicRepositoryPort topicRepository,
            CyclicScheduleRepositoryPort scheduleRepository,
            ScheduledSessionRepositoryPort sessionRepository,
            StudyExecutionLogRepositoryPort executionLogRepository,
            PlanKpiQueryService planKpiQueryService,
            CyclicScheduleEngine scheduleEngine,
            Clock clock
    ) {
        this.planRepository = planRepository;
        this.topicRepository = topicRepository;
        this.scheduleRepository = scheduleRepository;
        this.sessionRepository = sessionRepository;
        this.executionLogRepository = executionLogRepository;
        this.planKpiQueryService = planKpiQueryService;
        this.scheduleEngine = scheduleEngine;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ScheduleSummaryView> listSchedules(UUID planId, ScheduleStatus status) {
        List<CyclicSchedule> schedules = scheduleRepository.findAll(planId, status);
        if (schedules.isEmpty()) {
            return List.of();
        }

        Map<UUID, StudyPlan> plansById = new HashMap<>();
        Map<UUID, Map<UUID, StudyTopic>> topicsByPlan = new HashMap<>();

        List<ScheduleSummaryView> result = new ArrayList<>(schedules.size());
        for (CyclicSchedule schedule : schedules) {
            StudyPlan plan = plansById.computeIfAbsent(
                    schedule.planId(),
                    id -> planRepository.findById(id).orElse(null)
            );
            Map<UUID, StudyTopic> topicMap = topicsByPlan.computeIfAbsent(
                    schedule.planId(),
                    id -> topicRepository.findByPlanId(id).stream()
                            .collect(Collectors.toMap(StudyTopic::id, Function.identity()))
            );
            result.add(toSummaryView(schedule, plan != null ? plan.title() : "", topicMap));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ScheduleDetailView getScheduleDetail(UUID scheduleId) {
        CyclicSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cronograma cíclico não encontrado: " + scheduleId));
        return buildDetailView(schedule);
    }

    @Transactional
    public ScheduleDetailView createSchedule(CreateScheduleCommand cmd) {
        StudyPlan plan = planRepository.findById(cmd.planId())
                .orElseThrow(() -> new ResourceNotFoundException("Plano de estudos não encontrado: " + cmd.planId()));

        ZoneId zoneId = parseZoneId(cmd.timezone());
        List<StudyTopic> planTopics = topicRepository.findByPlanId(plan.id());
        Map<UUID, StudyTopic> topicMap = planTopics.stream()
                .collect(Collectors.toMap(StudyTopic::id, Function.identity()));

        List<CycleSlot> cycleSlots = buildCycleSlots(cmd.cycleTopicIds(), topicMap, plan.id(), true);
        List<ScheduleSlotWindow> slotWindows = buildSlotWindows(cmd.slotWindows());
        List<ScheduleCalendarException> exceptions = buildCalendarExceptions(cmd.calendarExceptions());
        short availableDaysMask = CyclicSchedule.toBitmask(cmd.availableDaysOfWeek());
        int horizonDays = cmd.projectionHorizonDays() != null
                ? cmd.projectionHorizonDays()
                : DEFAULT_PROJECTION_HORIZON_DAYS;

        OffsetDateTime now = OffsetDateTime.now(clock);
        CyclicSchedule schedule = new CyclicSchedule(
                UUID.randomUUID(),
                plan.id(),
                cmd.name(),
                ScheduleStatus.ATIVO,
                cmd.startDate(),
                zoneId,
                availableDaysMask,
                cmd.slotsPerDay(),
                horizonDays,
                cycleSlots,
                slotWindows,
                exceptions,
                now,
                now
        );

        CyclicSchedule saved = scheduleRepository.save(schedule);

        LocalDate horizonEnd = saved.startDate().plusDays(saved.projectionHorizonDays());
        List<ScheduledSession> projected = scheduleEngine.projectFutureSessions(
                saved,
                planTopics,
                List.of(),
                saved.startDate(),
                horizonEnd
        );
        sessionRepository.saveAll(projected);

        return buildDetailView(saved, plan.title(), topicMap);
    }

    @Transactional
    public ScheduleDetailView updateSchedule(UUID scheduleId, UpdateScheduleCommand cmd) {
        CyclicSchedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cronograma cíclico não encontrado: " + scheduleId));

        StudyPlan plan = planRepository.findById(existing.planId())
                .orElseThrow(() -> new ResourceNotFoundException("Plano de estudos não encontrado: " + existing.planId()));

        ZoneId zoneId = parseZoneId(cmd.timezone());
        List<StudyTopic> planTopics = topicRepository.findByPlanId(existing.planId());
        Map<UUID, StudyTopic> topicMap = planTopics.stream()
                .collect(Collectors.toMap(StudyTopic::id, Function.identity()));

        boolean requireEligible = existing.status() == ScheduleStatus.ATIVO;
        List<CycleSlot> cycleSlots = buildCycleSlots(cmd.cycleTopicIds(), topicMap, existing.planId(), requireEligible);
        List<ScheduleSlotWindow> slotWindows = buildSlotWindows(cmd.slotWindows());
        List<ScheduleCalendarException> exceptions = buildCalendarExceptions(cmd.calendarExceptions());
        short availableDaysMask = CyclicSchedule.toBitmask(cmd.availableDaysOfWeek());
        int horizonDays = cmd.projectionHorizonDays() != null
                ? cmd.projectionHorizonDays()
                : existing.projectionHorizonDays();

        OffsetDateTime now = OffsetDateTime.now(clock);
        CyclicSchedule updated = new CyclicSchedule(
                existing.id(),
                existing.planId(),
                cmd.name(),
                existing.status(),
                cmd.startDate(),
                zoneId,
                availableDaysMask,
                cmd.slotsPerDay(),
                horizonDays,
                cycleSlots,
                slotWindows,
                exceptions,
                existing.createdAt(),
                now
        );

        CyclicSchedule saved = scheduleRepository.save(updated);

        if (saved.status() == ScheduleStatus.ATIVO) {
            LocalDate anchorDate = resolveAnchorDate(saved, cmd.referenceDate());
            reprojectFromAnchor(saved, planTopics, anchorDate);
        }

        return buildDetailView(saved, plan.title(), topicMap);
    }

    @Transactional
    public ScheduleSummaryView updateScheduleStatus(
            UUID scheduleId,
            ScheduleStatus newStatus,
            LocalDate referenceDate
    ) {
        if (newStatus == null) {
            throw new DomainValidationException("status", "Status do cronograma é obrigatório.");
        }

        CyclicSchedule existing = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Cronograma cíclico não encontrado: " + scheduleId));

        OffsetDateTime now = OffsetDateTime.now(clock);
        CyclicSchedule updated = new CyclicSchedule(
                existing.id(),
                existing.planId(),
                existing.name(),
                newStatus,
                existing.startDate(),
                existing.timezone(),
                existing.availableDaysMask(),
                existing.slotsPerDay(),
                existing.projectionHorizonDays(),
                existing.cycleSlots(),
                existing.slotWindows(),
                existing.calendarExceptions(),
                existing.createdAt(),
                now
        );

        CyclicSchedule saved = scheduleRepository.save(updated);
        LocalDate anchorDate = resolveAnchorDate(saved, referenceDate);

        if (newStatus == ScheduleStatus.ARQUIVADO) {
            // Remove only future PENDENTE sessions; preserve 100% of terminal/historical sessions
            sessionRepository.deletePendingByScheduleIdFromDate(saved.id(), anchorDate);
        } else if (newStatus == ScheduleStatus.ATIVO && existing.status() != ScheduleStatus.ATIVO) {
            List<StudyTopic> planTopics = topicRepository.findByPlanId(saved.planId());
            reprojectFromAnchor(saved, planTopics, anchorDate);
        }

        StudyPlan plan = planRepository.findById(saved.planId()).orElse(null);
        Map<UUID, StudyTopic> topicMap = topicRepository.findByPlanId(saved.planId()).stream()
                .collect(Collectors.toMap(StudyTopic::id, Function.identity()));
        return toSummaryView(saved, plan != null ? plan.title() : "", topicMap);
    }

    @Transactional
    public void deleteSchedule(UUID scheduleId) {
        if (scheduleRepository.findById(scheduleId).isEmpty()) {
            throw new ResourceNotFoundException("Cronograma cíclico não encontrado: " + scheduleId);
        }
        if (executionLogRepository.existsByScheduleId(scheduleId)) {
            throw new HistoricalDataProtectedException(
                    "Não é possível excluir este cronograma porque já existem execuções registradas no histórico imutável. "
                            + "Arquive o cronograma para cancelar apenas sessões futuras preservando o histórico."
            );
        }
        sessionRepository.deleteByScheduleId(scheduleId);
        scheduleRepository.deleteById(scheduleId);
    }

    @Transactional
    public List<ScheduledSessionView> listSessions(
            LocalDate from,
            LocalDate to,
            UUID planId,
            UUID scheduleId,
            boolean includePausedSchedules
    ) {
        if (from == null || to == null) {
            throw new DomainValidationException("from", "Parâmetros 'from' e 'to' são obrigatórios.");
        }
        if (to.isBefore(from)) {
            throw new DomainValidationException("to", "A data 'to' deve ser maior ou igual à data 'from'.");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_SESSION_QUERY_DAYS) {
            throw new DomainValidationException(
                    "to",
                    "O intervalo máximo de consulta no calendário é de " + MAX_SESSION_QUERY_DAYS + " dias."
            );
        }

        // 1. Lazy projection extension for matching ATIVO schedules
        extendActiveSchedulesUpTo(to, planId, scheduleId);

        // 2. Fetch sessions in range
        List<ScheduledSession> rawSessions = sessionRepository.findByDateRange(from, to, planId, scheduleId);
        if (rawSessions.isEmpty()) {
            return List.of();
        }

        // 3. Load schedules referenced by rawSessions (and active schedules for conflict detection)
        Map<UUID, CyclicSchedule> schedulesById = new HashMap<>();
        for (CyclicSchedule s : scheduleRepository.findAll(null, null)) {
            schedulesById.put(s.id(), s);
        }

        List<ScheduledSession> visibleSessions = rawSessions.stream()
                .filter(session -> {
                    CyclicSchedule schedule = schedulesById.get(session.scheduleId());
                    if (schedule == null) {
                        return false;
                    }
                    if (session.isTerminal()) {
                        return true;
                    }
                    if (schedule.status() == ScheduleStatus.ATIVO) {
                        return true;
                    }
                    return includePausedSchedules && schedule.status() == ScheduleStatus.PAUSADO;
                })
                .toList();

        if (visibleSessions.isEmpty()) {
            return List.of();
        }

        // 4. Detect time conflicts across ALL active schedules (plus visible paused if requested)
        OffsetDateTime minStart = visibleSessions.stream()
                .map(ScheduledSession::plannedStartAt)
                .min(Comparator.naturalOrder())
                .orElseThrow();
        OffsetDateTime maxEnd = visibleSessions.stream()
                .map(ScheduledSession::plannedEndAt)
                .max(Comparator.naturalOrder())
                .orElseThrow();

        Map<UUID, ScheduledSession> conflictCandidates = new HashMap<>();
        for (ScheduledSession s : visibleSessions) {
            conflictCandidates.put(s.id(), s);
        }
        for (ScheduledSession overlapping : sessionRepository.findOverlappingWindow(minStart, maxEnd)) {
            CyclicSchedule sch = schedulesById.get(overlapping.scheduleId());
            if (sch != null && (sch.status() == ScheduleStatus.ATIVO
                    || overlapping.isTerminal()
                    || (includePausedSchedules && sch.status() == ScheduleStatus.PAUSADO))) {
                conflictCandidates.putIfAbsent(overlapping.id(), overlapping);
            }
        }

        Map<UUID, List<UUID>> conflictsBySessionId =
                scheduleEngine.detectTimeConflicts(new ArrayList<>(conflictCandidates.values()));

        return enrichSessions(visibleSessions, schedulesById, conflictsBySessionId);
    }

    @Transactional
    public ScheduledSessionView updateSessionPeriod(
            UUID sessionId,
            OffsetDateTime plannedStartAt,
            OffsetDateTime plannedEndAt
    ) {
        ScheduledSession existing = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Sessão agendada não encontrada: " + sessionId));

        if (existing.isTerminal()) {
            throw new HistoricalDataProtectedException(
                    "Sessões já encerradas (CONCLUIDO ou NAO_CONCLUIDO) são imutáveis e não podem ter período editado."
            );
        }
        if (plannedStartAt == null) {
            throw new DomainValidationException("plannedStartAt", "Data/hora de início prevista é obrigatória.");
        }
        if (plannedEndAt == null) {
            throw new DomainValidationException("plannedEndAt", "Data/hora de fim prevista é obrigatória.");
        }
        if (!plannedEndAt.isAfter(plannedStartAt)) {
            throw new DomainValidationException(
                    "plannedEndAt",
                    "Data/hora de fim prevista deve ser posterior ao início previsto."
            );
        }

        CyclicSchedule schedule = scheduleRepository.findById(existing.scheduleId())
                .orElseThrow(() -> new ResourceNotFoundException("Cronograma cíclico não encontrado: " + existing.scheduleId()));

        LocalDate newScheduledDate = plannedStartAt.atZoneSameInstant(schedule.timezone()).toLocalDate();
        ScheduledSession updated = existing.withPeriod(
                newScheduledDate,
                plannedStartAt,
                plannedEndAt,
                OffsetDateTime.now(clock)
        );

        ScheduledSession saved = sessionRepository.save(updated);

        Map<UUID, CyclicSchedule> schedulesById = new HashMap<>();
        for (CyclicSchedule s : scheduleRepository.findAll(null, null)) {
            schedulesById.put(s.id(), s);
        }

        List<ScheduledSession> overlapping = sessionRepository.findOverlappingWindow(plannedStartAt, plannedEndAt)
                .stream()
                .filter(s -> {
                    if (s.id().equals(saved.id())) {
                        return true;
                    }
                    CyclicSchedule sch = schedulesById.get(s.scheduleId());
                    return sch != null && (sch.status() == ScheduleStatus.ATIVO || s.isTerminal());
                })
                .toList();

        Map<UUID, List<UUID>> conflictsBySessionId = scheduleEngine.detectTimeConflicts(overlapping);
        return enrichSessions(List.of(saved), schedulesById, conflictsBySessionId).getFirst();
    }

    /**
     * Hook invoked when a topic transitions to/from DOMINADO or archived changes (FR-008, FR-009).
     * Re-projects only future PENDENTE sessions of ATIVO schedules that reference this topic.
     */
    @Transactional
    public void reprojectActiveSchedulesForTopic(UUID planId, UUID topicId) {
        List<CyclicSchedule> activeSchedules = scheduleRepository.findActiveByPlanId(planId);
        if (activeSchedules.isEmpty()) {
            return;
        }

        List<StudyTopic> planTopics = topicRepository.findByPlanId(planId);
        for (CyclicSchedule schedule : activeSchedules) {
            boolean referencesTopic = schedule.cycleSlots().stream()
                    .anyMatch(slot -> slot.topicId().equals(topicId));
            if (!referencesTopic) {
                continue;
            }
            LocalDate anchorDate = resolveAnchorDate(schedule, null);
            reprojectFromAnchor(schedule, planTopics, anchorDate);
        }
    }

    void extendActiveSchedulesUpTo(LocalDate requestedTo, UUID planId, UUID scheduleId) {
        List<CyclicSchedule> targetSchedules;
        if (scheduleId != null) {
            targetSchedules = scheduleRepository.findById(scheduleId)
                    .filter(s -> s.status() == ScheduleStatus.ATIVO)
                    .filter(s -> planId == null || s.planId().equals(planId))
                    .map(List::of)
                    .orElse(List.of());
        } else if (planId != null) {
            targetSchedules = scheduleRepository.findActiveByPlanId(planId);
        } else {
            targetSchedules = scheduleRepository.findAllActive();
        }

        if (targetSchedules.isEmpty()) {
            return;
        }

        Map<UUID, List<StudyTopic>> topicsByPlan = new HashMap<>();

        for (CyclicSchedule schedule : targetSchedules) {
            if (requestedTo.isBefore(schedule.startDate())) {
                continue;
            }
            Optional<LocalDate> maxScheduledDate = sessionRepository.findMaxScheduledDateByScheduleId(schedule.id());
            if (maxScheduledDate.isPresent() && !requestedTo.isAfter(maxScheduledDate.get())) {
                continue;
            }

            LocalDate extendFrom = maxScheduledDate
                    .map(d -> d.plusDays(1))
                    .orElse(schedule.startDate());
            if (extendFrom.isBefore(schedule.startDate())) {
                extendFrom = schedule.startDate();
            }

            LocalDate defaultHorizonEnd = extendFrom.plusDays(schedule.projectionHorizonDays());
            LocalDate extendTo = requestedTo.isAfter(defaultHorizonEnd) ? requestedTo : defaultHorizonEnd;

            List<StudyTopic> planTopics = topicsByPlan.computeIfAbsent(
                    schedule.planId(),
                    topicRepository::findByPlanId
            );
            List<ScheduledSession> existingSessions = sessionRepository.findByScheduleId(schedule.id());
            List<ScheduledSession> newSessions = scheduleEngine.projectFutureSessions(
                    schedule,
                    planTopics,
                    existingSessions,
                    extendFrom,
                    extendTo
            );
            if (!newSessions.isEmpty()) {
                sessionRepository.saveAll(newSessions);
            }
        }
    }

    private void reprojectFromAnchor(
            CyclicSchedule schedule,
            List<StudyTopic> planTopics,
            LocalDate anchorDate
    ) {
        Optional<LocalDate> previousMaxDate = sessionRepository.findMaxScheduledDateByScheduleId(schedule.id());
        LocalDate defaultHorizonEnd = anchorDate.plusDays(schedule.projectionHorizonDays());
        LocalDate horizonEnd = previousMaxDate
                .filter(d -> d.isAfter(defaultHorizonEnd))
                .orElse(defaultHorizonEnd);

        sessionRepository.deletePendingByScheduleIdFromDate(schedule.id(), anchorDate);
        List<ScheduledSession> remainingSessions = sessionRepository.findByScheduleId(schedule.id());

        List<ScheduledSession> newlyProjected = scheduleEngine.projectFutureSessions(
                schedule,
                planTopics,
                remainingSessions,
                anchorDate,
                horizonEnd
        );
        if (!newlyProjected.isEmpty()) {
            sessionRepository.saveAll(newlyProjected);
        }
    }

    private LocalDate resolveAnchorDate(CyclicSchedule schedule, LocalDate referenceDate) {
        LocalDate candidate = referenceDate != null
                ? referenceDate
                : LocalDate.now(clock.withZone(schedule.timezone()));
        return candidate.isBefore(schedule.startDate()) ? schedule.startDate() : candidate;
    }

    private ZoneId parseZoneId(String timezone) {
        if (timezone == null || timezone.trim().isEmpty()) {
            throw new DomainValidationException("timezone", "Fuso horário IANA é obrigatório.");
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (DateTimeException ex) {
            throw new DomainValidationException("timezone", "Fuso horário IANA inválido: " + timezone);
        }
    }

    private List<CycleSlot> buildCycleSlots(
            List<UUID> cycleTopicIds,
            Map<UUID, StudyTopic> topicMap,
            UUID planId,
            boolean requireAtLeastOneEligible
    ) {
        if (cycleTopicIds == null || cycleTopicIds.isEmpty()) {
            throw new DomainValidationException(
                    "cycleTopicIds",
                    "Informe ao menos um tópico para compor o ciclo."
            );
        }

        List<CycleSlot> slots = new ArrayList<>(cycleTopicIds.size());
        int eligibleCount = 0;
        for (int i = 0; i < cycleTopicIds.size(); i++) {
            UUID topicId = cycleTopicIds.get(i);
            StudyTopic topic = topicMap.get(topicId);
            if (topic == null) {
                throw new DomainValidationException(
                        "cycleTopicIds",
                        "Tópico " + topicId + " não pertence ao plano " + planId + "."
                );
            }
            if (topic.isEligibleForCycleProjection()) {
                eligibleCount++;
            }
            slots.add(new CycleSlot(UUID.randomUUID(), topicId, i));
        }

        if (requireAtLeastOneEligible && eligibleCount == 0) {
            throw new DomainValidationException(
                    "cycleTopicIds",
                    "O cronograma ativo precisa conter ao menos um tópico elegível (não arquivado e não dominado)."
            );
        }

        return slots;
    }

    private List<ScheduleSlotWindow> buildSlotWindows(List<SlotWindowInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new DomainValidationException("slotWindows", "Informe ao menos uma janela de horário.");
        }
        return inputs.stream()
                .map(in -> new ScheduleSlotWindow(
                        UUID.randomUUID(),
                        in.slotIndex(),
                        in.startTime(),
                        in.endTime(),
                        in.crossesMidnight()
                ))
                .sorted(Comparator.comparingInt(ScheduleSlotWindow::slotIndex))
                .toList();
    }

    private List<ScheduleCalendarException> buildCalendarExceptions(List<CalendarExceptionInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        return inputs.stream()
                .map(in -> new ScheduleCalendarException(
                        UUID.randomUUID(),
                        in.exceptionDate(),
                        in.exceptionType(),
                        in.reason()
                ))
                .sorted(Comparator.comparing(ScheduleCalendarException::exceptionDate))
                .toList();
    }

    private ScheduleSummaryView toSummaryView(
            CyclicSchedule schedule,
            String planTitle,
            Map<UUID, StudyTopic> topicMap
    ) {
        int activeSlotsCount = (int) schedule.cycleSlots().stream()
                .filter(slot -> {
                    StudyTopic topic = topicMap.get(slot.topicId());
                    return topic != null && topic.isEligibleForCycleProjection();
                })
                .count();
        return new ScheduleSummaryView(schedule, planTitle, activeSlotsCount);
    }

    private ScheduleDetailView buildDetailView(CyclicSchedule schedule) {
        StudyPlan plan = planRepository.findById(schedule.planId()).orElse(null);
        Map<UUID, StudyTopic> topicMap = topicRepository.findByPlanId(schedule.planId()).stream()
                .collect(Collectors.toMap(StudyTopic::id, Function.identity()));
        return buildDetailView(schedule, plan != null ? plan.title() : "", topicMap);
    }

    private ScheduleDetailView buildDetailView(
            CyclicSchedule schedule,
            String planTitle,
            Map<UUID, StudyTopic> topicMap
    ) {
        List<CycleSlotDetailView> slotDetails = schedule.cycleSlots().stream()
                .sorted(Comparator.comparingInt(CycleSlot::slotOrder))
                .map(slot -> {
                    StudyTopic topic = topicMap.get(slot.topicId());
                    if (topic == null) {
                        return null;
                    }
                    return new CycleSlotDetailView(
                            slot.slotOrder(),
                            topic,
                            topic.isEligibleForCycleProjection()
                    );
                })
                .filter(item -> item != null)
                .toList();

        int activeSlotsCount = (int) slotDetails.stream()
                .filter(CycleSlotDetailView::eligibleForProjection)
                .count();

        return new ScheduleDetailView(schedule, planTitle, activeSlotsCount, slotDetails);
    }

    List<ScheduledSessionView> enrichSessionsWithConflicts(List<ScheduledSession> sessions) {
        if (sessions == null || sessions.isEmpty()) {
            return List.of();
        }
        Map<UUID, CyclicSchedule> schedulesById = new HashMap<>();
        for (CyclicSchedule s : scheduleRepository.findAll(null, null)) {
            schedulesById.put(s.id(), s);
        }

        OffsetDateTime minStart = sessions.stream()
                .map(ScheduledSession::plannedStartAt)
                .min(Comparator.naturalOrder())
                .orElseThrow();
        OffsetDateTime maxEnd = sessions.stream()
                .map(ScheduledSession::plannedEndAt)
                .max(Comparator.naturalOrder())
                .orElseThrow();

        Map<UUID, ScheduledSession> conflictCandidates = new HashMap<>();
        for (ScheduledSession s : sessions) {
            conflictCandidates.put(s.id(), s);
        }
        for (ScheduledSession overlapping : sessionRepository.findOverlappingWindow(minStart, maxEnd)) {
            CyclicSchedule sch = schedulesById.get(overlapping.scheduleId());
            if (sch != null && (sch.status() == ScheduleStatus.ATIVO || overlapping.isTerminal())) {
                conflictCandidates.putIfAbsent(overlapping.id(), overlapping);
            }
        }

        Map<UUID, List<UUID>> conflictsBySessionId =
                scheduleEngine.detectTimeConflicts(new ArrayList<>(conflictCandidates.values()));
        return enrichSessions(sessions, schedulesById, conflictsBySessionId);
    }

    List<ScheduledSessionView> enrichSessions(
            List<ScheduledSession> sessions,
            Map<UUID, CyclicSchedule> schedulesById,
            Map<UUID, List<UUID>> conflictsBySessionId
    ) {
        if (sessions == null || sessions.isEmpty()) {
            return List.of();
        }
        Set<UUID> planIds = new HashSet<>();
        Set<UUID> topicIds = new HashSet<>();
        for (ScheduledSession s : sessions) {
            planIds.add(s.planId());
            topicIds.add(s.topicId());
        }

        Map<UUID, StudyTopic> topicsById = new HashMap<>();
        Map<UUID, TopicQuestionAggregate> aggregatesByTopicId = new HashMap<>();
        for (UUID planId : planIds) {
            for (StudyTopic topic : topicRepository.findByPlanId(planId)) {
                topicsById.put(topic.id(), topic);
            }
            aggregatesByTopicId.putAll(executionLogRepository.aggregateByPlanId(planId));
        }
        Map<UUID, List<StudyExecutionLog>> recentExecutionsByTopicId =
                executionLogRepository.findRecentByTopicIds(topicIds, DEFAULT_RECENT_EXECUTIONS_LIMIT);

        List<ScheduledSessionView> views = new ArrayList<>(sessions.size());
        for (ScheduledSession session : sessions) {
            CyclicSchedule schedule = schedulesById.get(session.scheduleId());
            StudyTopic topic = topicsById.get(session.topicId());
            if (schedule == null || topic == null) {
                continue;
            }
            TopicQuestionAggregate aggregate = aggregatesByTopicId.getOrDefault(
                    topic.id(),
                    TopicQuestionAggregate.empty(topic.id())
            );
            int done = aggregate.questionsDone();
            int correct = aggregate.questionsCorrect();
            BigDecimal accuracy = planKpiQueryService.calculateTopicAccuracy(done, correct);

            List<UUID> conflictingIds = conflictsBySessionId.getOrDefault(session.id(), List.of());
            List<StudyExecutionLog> recentExecutions =
                    recentExecutionsByTopicId.getOrDefault(topic.id(), List.of());
            views.add(new ScheduledSessionView(
                    session,
                    schedule.name(),
                    topic,
                    done,
                    correct,
                    accuracy,
                    !conflictingIds.isEmpty(),
                    conflictingIds,
                    recentExecutions
            ));
        }
        return views;
    }
}

