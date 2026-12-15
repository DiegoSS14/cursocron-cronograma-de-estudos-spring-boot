package com.cursocron.domain.ingestion;

import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.model.PlanOrigin;

import java.util.List;

public record StudyPlanDraft(
        String title,
        String targetExam,
        PlanOrigin origin,
        List<StudyTopicDraft> topics
) {

    public StudyPlanDraft {
        if (title == null || title.trim().isEmpty()) {
            throw new DomainValidationException("title", "Título do plano é obrigatório.");
        }
        title = title.trim();
        if (title.length() > 160) {
            throw new DomainValidationException("title", "Título do plano deve ter no máximo 160 caracteres.");
        }
        if (targetExam == null || targetExam.trim().isEmpty()) {
            throw new DomainValidationException("targetExam", "Concurso ou banca alvo é obrigatório.");
        }
        targetExam = targetExam.trim();
        if (targetExam.length() > 160) {
            throw new DomainValidationException("targetExam", "Concurso ou banca alvo deve ter no máximo 160 caracteres.");
        }
        if (origin == null) {
            throw new DomainValidationException("origin", "Origem do plano é obrigatória.");
        }
        topics = topics == null ? List.of() : List.copyOf(topics);
    }
}

