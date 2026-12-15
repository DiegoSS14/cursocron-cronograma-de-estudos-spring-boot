package com.cursocron.interfaces.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreateScheduleRequest(
        @NotNull(message = "planId é obrigatório.")
        UUID planId,

        @NotBlank(message = "Nome do cronograma é obrigatório.")
        @Size(max = 120, message = "Nome do cronograma deve ter no máximo 120 caracteres.")
        String name,

        @NotNull(message = "Data de início é obrigatória.")
        LocalDate startDate,

        @NotBlank(message = "Fuso horário IANA é obrigatório.")
        @Size(max = 64, message = "Fuso horário deve ter no máximo 64 caracteres.")
        String timezone,

        @NotEmpty(message = "Informe ao menos um dia da semana disponível.")
        List<@NotNull(message = "Dia da semana não pode ser nulo.") DayOfWeek> availableDaysOfWeek,

        @NotNull(message = "slotsPerDay é obrigatório.")
        @Min(value = 1, message = "slotsPerDay deve ser no mínimo 1.")
        @Max(value = 12, message = "slotsPerDay deve ser no máximo 12.")
        Integer slotsPerDay,

        @NotEmpty(message = "Informe ao menos uma janela de horário.")
        List<@NotNull @Valid SlotWindowDto> slotWindows,

        @NotEmpty(message = "Informe ao menos um tópico no ciclo.")
        List<@NotNull(message = "topicId no ciclo não pode ser nulo.") UUID> cycleTopicIds,

        List<@NotNull @Valid CalendarExceptionDto> calendarExceptions,

        @Min(value = 7, message = "Horizonte de projeção deve ser no mínimo 7 dias.")
        @Max(value = 90, message = "Horizonte de projeção deve ser no máximo 90 dias.")
        Integer projectionHorizonDays
) {}

