package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.CalendarExceptionInput;
import com.cursocron.domain.model.CalendarExceptionType;
import com.cursocron.domain.model.ScheduleCalendarException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;

public record CalendarExceptionDto(
        @NotNull(message = "Data da exceção é obrigatória.")
        LocalDate exceptionDate,

        @NotNull(message = "Tipo da exceção (BLOCKED ou AVAILABLE) é obrigatório.")
        CalendarExceptionType exceptionType,

        @Size(max = 160, message = "Motivo da exceção deve ter no máximo 160 caracteres.")
        String reason,

        DayOfWeek sourceDayOfWeek
) {
    public CalendarExceptionInput toInput() {
        return new CalendarExceptionInput(exceptionDate, exceptionType, reason, sourceDayOfWeek);
    }

    public static CalendarExceptionDto from(ScheduleCalendarException exception) {
        return new CalendarExceptionDto(
                exception.exceptionDate(),
                exception.exceptionType(),
                exception.reason(),
                exception.sourceDayOfWeek()
        );
    }
}
