package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record CyclicSchedule(
        UUID id,
        UUID planId,
        String name,
        ScheduleStatus status,
        LocalDate startDate,
        ZoneId timezone,
        short availableDaysMask,
        int slotsPerDay,
        int projectionHorizonDays,
        List<CycleSlot> cycleSlots,
        List<ScheduleSlotWindow> slotWindows,
        List<ScheduleCalendarException> calendarExceptions,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public record CycleSlot(UUID id, UUID topicId, int slotOrder) {
        public CycleSlot {
            if (id == null) {
                throw new DomainValidationException("cycleSlots.id", "Identificador do slot do ciclo é obrigatório.");
            }
            if (topicId == null) {
                throw new DomainValidationException("cycleSlots.topicId", "Tópico do slot do ciclo é obrigatório.");
            }
            if (slotOrder < 0) {
                throw new DomainValidationException("cycleSlots.slotOrder", "Ordem do slot deve ser maior ou igual a zero.");
            }
        }
    }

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
        if (timezone == null) {
            throw new DomainValidationException("timezone", "Fuso horário IANA do cronograma é obrigatório.");
        }
        if (availableDaysMask < 1 || availableDaysMask > 127) {
            throw new DomainValidationException(
                    "availableDaysOfWeek",
                    "Informe ao menos um dia da semana disponível."
            );
        }
        if (slotsPerDay < 1 || slotsPerDay > 12) {
            throw new DomainValidationException(
                    "slotsPerDay",
                    "Quantidade de slots por dia deve estar entre 1 e 12."
            );
        }
        if (projectionHorizonDays < 7 || projectionHorizonDays > 90) {
            throw new DomainValidationException(
                    "projectionHorizonDays",
                    "Horizonte de projeção deve estar entre 7 e 90 dias."
            );
        }
        cycleSlots = cycleSlots == null ? List.of() : List.copyOf(cycleSlots);
        if (status == ScheduleStatus.ATIVO && cycleSlots.isEmpty()) {
            throw new DomainValidationException(
                    "cycleTopicIds",
                    "Um cronograma ativo deve possuir ao menos um tópico configurado no ciclo."
            );
        }
        Set<Integer> slotOrders = new HashSet<>();
        for (CycleSlot slot : cycleSlots) {
            if (!slotOrders.add(slot.slotOrder())) {
                throw new DomainValidationException(
                        "cycleSlots",
                        "Posições de slotOrder no ciclo não podem se repetir."
                );
            }
        }

        slotWindows = slotWindows == null ? List.of() : List.copyOf(slotWindows);
        if (slotWindows.size() != slotsPerDay) {
            throw new DomainValidationException(
                    "slotWindows",
                    "Deve existir exatamente uma janela de horário para cada slot do dia (0.." + (slotsPerDay - 1) + ")."
            );
        }
        Set<Integer> windowIndices = new HashSet<>();
        for (ScheduleSlotWindow window : slotWindows) {
            if (window.slotIndex() < 0 || window.slotIndex() >= slotsPerDay) {
                throw new DomainValidationException(
                        "slotWindows",
                        "slotIndex deve estar entre 0 e " + (slotsPerDay - 1) + "."
                );
            }
            if (!windowIndices.add(window.slotIndex())) {
                throw new DomainValidationException(
                        "slotWindows",
                        "Janelas de horário não podem repetir o mesmo slotIndex."
                );
            }
        }

        calendarExceptions = calendarExceptions == null ? List.of() : List.copyOf(calendarExceptions);
        Set<LocalDate> exceptionDates = new HashSet<>();
        for (ScheduleCalendarException exception : calendarExceptions) {
            if (!exceptionDates.add(exception.exceptionDate())) {
                throw new DomainValidationException(
                        "calendarExceptions",
                        "Não é permitido cadastrar duas exceções na mesma data."
                );
            }
        }

        if (createdAt == null) {
            throw new DomainValidationException("createdAt", "Data de criação é obrigatória.");
        }
        if (updatedAt == null) {
            throw new DomainValidationException("updatedAt", "Data de atualização é obrigatória.");
        }
    }

    public static short toBitmask(Set<DayOfWeek> days) {
        if (days == null || days.isEmpty()) {
            throw new DomainValidationException(
                    "availableDaysOfWeek",
                    "Informe ao menos um dia da semana disponível."
            );
        }
        int mask = 0;
        for (DayOfWeek day : days) {
            mask |= (1 << (day.getValue() - 1));
        }
        return (short) mask;
    }

    public Set<DayOfWeek> availableDaysOfWeek() {
        EnumSet<DayOfWeek> result = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if ((availableDaysMask & (1 << (day.getValue() - 1))) != 0) {
                result.add(day);
            }
        }
        return result;
    }

    public boolean isDateAvailable(LocalDate date) {
        for (ScheduleCalendarException exception : calendarExceptions) {
            if (exception.exceptionDate().equals(date)) {
                return exception.exceptionType() == CalendarExceptionType.AVAILABLE;
            }
        }
        int bit = 1 << (date.getDayOfWeek().getValue() - 1);
        return (availableDaysMask & bit) != 0;
    }
}

