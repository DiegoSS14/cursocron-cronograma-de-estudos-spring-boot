package com.cursocron.domain.ingestion;

import com.cursocron.domain.model.StudyPlan;

public interface PlanIngestionService {

    /**
     * Fronteira única de entrada para criação de planos de estudos (Princípio I).
     * Aceita qualquer origem válida (MANUAL ou AI_GENERATED) aplicando as mesmas
     * validações canônicas, inicializando tópicos como NAO_INICIADO e persistindo
     * plano e tópicos atomicamente.
     */
    StudyPlan ingest(StudyPlanDraft draft);
}

