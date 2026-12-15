package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.LocalTime;
import java.util.UUID;

public record ScheduleSlotWindow(
        UUID id,
        int slotIndex,
        LocalTime startTime,
        LocalTime endTime,
        boolean crossesMidnight
) {

    public ScheduleSlotWindow {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador da janela de horário é obrigatório.");
        }
        if (slotIndex < 0) {
            throw new DomainValidationException("slotIndex", "Índice do slot deve ser maior ou igual a zero.");
        }
        if (startTime == null) {
            throw new DomainValidationException("startTime", "Hora de início é obrigatória.");
        }
        if (endTime == null) {
            throw new DomainValidationException("endTime", "Hora de fim é obrigatória.");
        }
        if (!crossesMidnight && !endTime.isAfter(startTime)) {
            throw new DomainValidationException(
                    "endTime",
                    "Hora de fim deve ser posterior à hora de início quando não cruza meia-noite."
            );
        }
        if (crossesMidnight && endTime.equals(startTime)) {
            throw new DomainValidationException(
                    "endTime",
                    "Hora de fim não pode ser igual à hora de início."
            );
        }
    }
}

