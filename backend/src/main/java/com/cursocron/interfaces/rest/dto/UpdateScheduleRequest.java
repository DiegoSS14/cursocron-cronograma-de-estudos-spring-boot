package com.cursocron.interfaces.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record UpdateScheduleRequest(
        @NotBlank(message = "Nome do cronograma é obrigatório.")
        @Size(max = 120, message = "Nome do cronograma deve ter no máximo 120 caracteres.")
        String name,

        @NotNull(message = "Data de início é obrigatória.")
        LocalDate startDate,

        @NotNull(message = "Data fim é obrigatória.")
        LocalDate endDate,

        @NotBlank(message = "Fuso horário IANA é obrigatório.")
        @Size(max = 64, message = "Fuso horário deve ter no máximo 64 caracteres.")
        String timezone,

        @NotNull(message = "Informe os dias da semana e seus slots (weekDays).")
        List<@NotNull(message = "Item de weekDays não pode ser nulo.") @Valid WeekDaySlotsDto> weekDays,

        List<@NotNull(message = "Exceção de calendário não pode ser nula.") @Valid CalendarExceptionDto> calendarExceptions,

        LocalDate referenceDate
) {}
