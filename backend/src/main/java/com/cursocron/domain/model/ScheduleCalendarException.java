package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.UUID;

public record ScheduleCalendarException(
        UUID id,
        LocalDate exceptionDate,
        CalendarExceptionType exceptionType,
        String reason,
        DayOfWeek sourceDayOfWeek
) {

    public ScheduleCalendarException(
            UUID id,
            LocalDate exceptionDate,
            CalendarExceptionType exceptionType,
            String reason
    ) {
        this(id, exceptionDate, exceptionType, reason, null);
    }

    public ScheduleCalendarException {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador da exceção de calendário é obrigatório.");
        }
        if (exceptionDate == null) {
            throw new DomainValidationException("exceptionDate", "Data da exceção é obrigatória.");
        }
        if (exceptionType == null) {
            throw new DomainValidationException("exceptionType", "Tipo da exceção (BLOCKED ou AVAILABLE) é obrigatório.");
        }
        if (reason != null) {
            String trimmed = reason.trim();
            if (trimmed.length() > 160) {
                throw new DomainValidationException("reason", "Motivo da exceção deve ter no máximo 160 caracteres.");
            }
            reason = trimmed.isEmpty() ? null : trimmed;
        }
        if (exceptionType == CalendarExceptionType.BLOCKED) {
            sourceDayOfWeek = null;
        }
    }
}
