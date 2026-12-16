package com.cursocron.domain.model;

import com.cursocron.domain.exception.DomainValidationException;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

public record DaySlot(
        UUID id,
        DayOfWeek dayOfWeek,
        int position,
        LocalTime startTime,
        LocalTime endTime,
        boolean crossesMidnight,
        UUID topicId
) {

    private static final int SECONDS_PER_DAY = 24 * 60 * 60;

    public DaySlot {
        if (id == null) {
            throw new DomainValidationException("id", "Identificador do slot do dia é obrigatório.");
        }
        if (dayOfWeek == null) {
            throw new DomainValidationException("dayOfWeek", "Dia da semana do slot é obrigatório.");
        }
        if (position < 0) {
            throw new DomainValidationException("position", "Posição do slot deve ser maior ou igual a zero.");
        }
        if (startTime == null) {
            throw new DomainValidationException("startTime", "Hora de início do slot é obrigatória.");
        }
        if (endTime == null) {
            throw new DomainValidationException("endTime", "Hora de fim do slot é obrigatória.");
        }
        if (!crossesMidnight && !endTime.isAfter(startTime)) {
            throw new DomainValidationException(
                    "endTime",
                    "Hora de fim deve ser posterior à hora de início quando o slot não cruza meia-noite."
            );
        }
        if (crossesMidnight && endTime.equals(startTime)) {
            throw new DomainValidationException(
                    "endTime",
                    "Hora de fim não pode ser igual à hora de início."
            );
        }
        if (topicId == null) {
            throw new DomainValidationException("topicId", "Tópico do slot é obrigatório.");
        }
    }

    public int startSecondOfDay() {
        return startTime.toSecondOfDay();
    }

    public int endSecondExtended() {
        return crossesMidnight
                ? endTime.toSecondOfDay() + SECONDS_PER_DAY
                : endTime.toSecondOfDay();
    }

    public boolean overlapsSameDay(DaySlot other) {
        if (other == null) {
            return false;
        }
        return this.startSecondOfDay() < other.endSecondExtended()
                && other.startSecondOfDay() < this.endSecondExtended();
    }
}

