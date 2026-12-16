package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record CyclicSchedule(
        UUID id,
        UUID planId,
        String name,
        ScheduleStatus status,
        LocalDate startDate,
        LocalDate endDate,
        ZoneId timezone,
        List<DaySlot> daySlots,
        List<ScheduleCalendarException> calendarExceptions,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static final int MAX_SLOTS_PER_DAY = 12;

    private static final Comparator<DaySlot> CANONICAL_DAY_SLOT_ORDER = Comparator
            .comparingInt((DaySlot slot) -> slot.dayOfWeek().getValue())
            .thenComparingInt(DaySlot::position);

    public CyclicSchedule {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador do cronograma é obrigatório.");
        }
        if (planId == null) {
            throw new DomainValidationException("planId", "Plano do cronograma é obrigatório.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new DomainValidationException("name", "Nome do cronograma é obrigatório.");
        }
        name = name.trim();
        if (name.length() > 120) {
            throw new DomainValidationException("name", "Nome do cronograma deve ter no máximo 120 caracteres.");
        }
        if (status == null) {
            throw new DomainValidationException("status", "Status do cronograma é obrigatório.");
        }
        if (startDate == null) {
            throw new DomainValidationException("startDate", "Data de início do cronograma é obrigatória.");
        }
        if (endDate == null) {
            throw new DomainValidationException("endDate", "Data fim do cronograma é obrigatória.");
        }
        if (endDate.isBefore(startDate)) {
            throw new DomainValidationException(
                    "endDate",
                    "Data fim do cronograma deve ser maior ou igual à data de início."
            );
        }
        if (endDate.isAfter(startDate.plusYears(1))) {
            throw new DomainValidationException(
                    "endDate",
                    "Data fim do cronograma não pode exceder 1 ano após a data de início."
            );
        }
        if (timezone == null) {
            throw new DomainValidationException("timezone", "Fuso horário IANA do cronograma é obrigatório.");
        }

        List<DaySlot> normalizedSlots = (daySlots == null ? List.<DaySlot>of() : daySlots).stream()
                .map(slot -> {
                    if (slot == null) {
                        throw new DomainValidationException("weekDays", "Slot do dia não pode ser nulo.");
                    }
                    return slot;
                })
                .sorted(CANONICAL_DAY_SLOT_ORDER)
                .toList();

        if (status == ScheduleStatus.ATIVO && normalizedSlots.isEmpty()) {
            throw new DomainValidationException(
                    "weekDays",
                    "Um cronograma ativo deve possuir ao menos um slot configurado em ao menos um dia da semana."
            );
        }

        Map<DayOfWeek, List<DaySlot>> byDay = new EnumMap<>(DayOfWeek.class);
        for (DaySlot slot : normalizedSlots) {
            byDay.computeIfAbsent(slot.dayOfWeek(), ignored -> new ArrayList<>()).add(slot);
        }

        Set<DayOfWeek> configuredDays = EnumSet.noneOf(DayOfWeek.class);
        for (Map.Entry<DayOfWeek, List<DaySlot>> entry : byDay.entrySet()) {
            DayOfWeek day = entry.getKey();
            List<DaySlot> slotsForDay = entry.getValue();
            if (!slotsForDay.isEmpty()) {
                configuredDays.add(day);
            }
            if (slotsForDay.size() > MAX_SLOTS_PER_DAY) {
                throw new DomainValidationException(
                        "daySlots[" + day.getValue() + "]",
                        "Cada dia da semana pode ter no máximo " + MAX_SLOTS_PER_DAY + " slots."
                );
            }

            Set<Integer> positions = new HashSet<>();
            for (DaySlot slot : slotsForDay) {
                if (!positions.add(slot.position())) {
                    throw new DomainValidationException(
                            "daySlots[" + day.getValue() + "][" + slot.position() + "]",
                            "Posições de slot no mesmo dia da semana não podem se repetir."
                    );
                }
            }

            for (int i = 0; i < slotsForDay.size(); i++) {
                DaySlot first = slotsForDay.get(i);
                for (int j = i + 1; j < slotsForDay.size(); j++) {
                    DaySlot second = slotsForDay.get(j);
                    if (first.overlapsSameDay(second)) {
                        throw new DomainValidationException(
                                "daySlots[" + day.getValue() + "][" + second.position() + "]",
                                "Os slots nas posições " + first.position() + " e " + second.position()
                                        + " possuem horários sobrepostos em " + day + "."
                        );
                    }
                }
            }
        }
        daySlots = List.copyOf(normalizedSlots);

        List<ScheduleCalendarException> normalizedExceptions = calendarExceptions == null
                ? List.of()
                : List.copyOf(calendarExceptions);
        Set<LocalDate> exceptionDates = new HashSet<>();
        for (int i = 0; i < normalizedExceptions.size(); i++) {
            ScheduleCalendarException exception = normalizedExceptions.get(i);
            if (exception == null) {
                throw new DomainValidationException("calendarExceptions", "Exceção de calendário não pode ser nula.");
            }
            if (!exceptionDates.add(exception.exceptionDate())) {
                throw new DomainValidationException(
                        "calendarExceptions",
                        "Não é permitido cadastrar duas exceções na mesma data."
                );
            }
            if (exception.exceptionType() == CalendarExceptionType.AVAILABLE) {
                DayOfWeek exceptionWeekday = exception.exceptionDate().getDayOfWeek();
                DayOfWeek sourceDay = exception.sourceDayOfWeek();
                if (sourceDay == null) {
                    if (!configuredDays.contains(exceptionWeekday)) {
                        throw new DomainValidationException(
                                "calendarExceptions[" + i + "].sourceDayOfWeek",
                                "Dia de origem (sourceDayOfWeek) é obrigatório para exceção AVAILABLE em dia da semana sem slots."
                        );
                    }
                } else if (!configuredDays.contains(sourceDay)) {
                    throw new DomainValidationException(
                            "calendarExceptions[" + i + "].sourceDayOfWeek",
                            "Dia de origem (sourceDayOfWeek) deve apontar para um dia da semana que possua slots configurados."
                    );
                }
            }
        }
        calendarExceptions = normalizedExceptions;

        if (createdAt == null) {
            throw new DomainValidationException("createdAt", "Data de criação é obrigatória.");
        }
        if (updatedAt == null) {
            throw new DomainValidationException("updatedAt", "Data de atualização é obrigatória.");
        }
    }

    public List<DaySlot> slotsForDayOfWeek(DayOfWeek dayOfWeek) {
        if (dayOfWeek == null) {
            return List.of();
        }
        return daySlots.stream()
                .filter(slot -> slot.dayOfWeek() == dayOfWeek)
                .sorted(Comparator.comparingInt(DaySlot::position))
                .toList();
    }

    public List<DaySlot> slotsFor(LocalDate date) {
        if (date == null || date.isBefore(startDate) || date.isAfter(endDate)) {
            return List.of();
        }
        return slotsForInternal(date);
    }

    public List<DaySlot> slotsForUnclamped(LocalDate date) {
        if (date == null || date.isBefore(startDate)) {
            return List.of();
        }
        return slotsForInternal(date);
    }

    private List<DaySlot> slotsForInternal(LocalDate date) {
        for (ScheduleCalendarException exception : calendarExceptions) {
            if (exception.exceptionDate().equals(date)) {
                if (exception.exceptionType() == CalendarExceptionType.BLOCKED) {
                    return List.of();
                }
                DayOfWeek effectiveDay = exception.sourceDayOfWeek() != null
                        ? exception.sourceDayOfWeek()
                        : date.getDayOfWeek();
                return slotsForDayOfWeek(effectiveDay);
            }
        }
        return slotsForDayOfWeek(date.getDayOfWeek());
    }

    public boolean isActiveOn(LocalDate date) {
        return !slotsFor(date).isEmpty();
    }

    public Set<DayOfWeek> configuredDaysOfWeek() {
        EnumSet<DayOfWeek> result = EnumSet.noneOf(DayOfWeek.class);
        for (DaySlot slot : daySlots) {
            result.add(slot.dayOfWeek());
        }
        return result;
    }

    public int weeklyOrdinalOf(DaySlot targetSlot) {
        Objects.requireNonNull(targetSlot, "targetSlot must not be null");
        for (int i = 0; i < daySlots.size(); i++) {
            DaySlot current = daySlots.get(i);
            if (current.dayOfWeek() == targetSlot.dayOfWeek() && current.position() == targetSlot.position()) {
                return i;
            }
        }
        return 0;
    }

    public int cycleRoundForDate(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        LocalDate startWeekMonday = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate targetWeekMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        long weeks = ChronoUnit.WEEKS.between(startWeekMonday, targetWeekMonday);
        return (int) Math.max(1L, weeks + 1L);
    }
}
