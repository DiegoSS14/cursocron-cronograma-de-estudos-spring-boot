package com.cursocron.contract;

import com.cursocron.application.port.StudyPlanRepositoryPort;
import com.cursocron.application.port.StudyTopicRepositoryPort;
import com.cursocron.application.usecase.DefaultPlanIngestionService;
import com.cursocron.domain.exception.DomainValidationException;
import com.cursocron.domain.ingestion.PlanIngestionService;
import com.cursocron.domain.ingestion.StudyPlanDraft;
import com.cursocron.domain.ingestion.StudyTopicDraft;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.PlanOrigin;
import com.cursocron.domain.model.PlanStatus;
import com.cursocron.domain.model.StudyPlan;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlanOriginDecouplingContractTest {

    private InMemoryPlanRepository planRepository;
    private InMemoryTopicRepository topicRepository;
    private PlanIngestionService ingestionService;

    @BeforeEach
    void setUp() {
        planRepository = new InMemoryPlanRepository();
        topicRepository = new InMemoryTopicRepository();
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        ingestionService = new DefaultPlanIngestionService(planRepository, topicRepository, fixedClock);
    }

    @Test
    void shouldIngestManualAndAiGeneratedPlansIdenticallyThroughCanonicalContract() {
        List<StudyTopicDraft> canonicalTopics = List.of(
                new StudyTopicDraft(
                        ParetoBlock.PRINCIPAL,
                        "Direito Administrativo",
                        "Atos Administrativos",
                        TopicPriority.ALTA,
                        0,
                        "Resolver 30 questões da banca e revisar súmulas",
                        150
                ),
                new StudyTopicDraft(
                        ParetoBlock.BAIXO_RISCO,
                        "Atualidades",
                        "Tópicos Recentes de Economia",
                        TopicPriority.BAIXA,
                        0,
                        "Consulta pontual de resumos mensais",
                        20
                )
        );

        StudyPlan manualPlan = ingestionService.ingest(new StudyPlanDraft(
                "Concurso Banco do Brasil",
                "Cesgranrio",
                PlanOrigin.MANUAL,
                canonicalTopics
        ));

        StudyPlan aiPlan = ingestionService.ingest(new StudyPlanDraft(
                "Concurso Banco do Brasil",
                "Cesgranrio",
                PlanOrigin.AI_GENERATED,
                canonicalTopics
        ));

        assertThat(manualPlan.origin()).isEqualTo(PlanOrigin.MANUAL);
        assertThat(aiPlan.origin()).isEqualTo(PlanOrigin.AI_GENERATED);

        for (StudyPlan ingested : List.of(manualPlan, aiPlan)) {
            assertThat(ingested.id()).isNotNull();
            assertThat(ingested.status()).isEqualTo(PlanStatus.ATIVO);
            assertThat(ingested.title()).isEqualTo("Concurso Banco do Brasil");
            assertThat(ingested.targetExam()).isEqualTo("Cesgranrio");
            assertThat(ingested.topics()).hasSize(2);

            assertThat(ingested.topics())
                    .allSatisfy(topic -> {
                        assertThat(topic.id()).isNotNull();
                        assertThat(topic.planId()).isEqualTo(ingested.id());
                        assertThat(topic.status()).isEqualTo(TopicStatus.NAO_INICIADO);
                        assertThat(topic.archived()).isFalse();
                    });

            assertThat(ingested.topics())
                    .extracting(StudyTopic::block)
                    .containsExactly(ParetoBlock.PRINCIPAL, ParetoBlock.BAIXO_RISCO);

            assertThat(planRepository.findById(ingested.id())).isPresent();
            assertThat(topicRepository.findByPlanId(ingested.id())).hasSize(2);
        }
    }

    @Test
    void shouldAllowEmptyTopicsListWhenCreatingManualPlan() {
        StudyPlan plan = ingestionService.ingest(new StudyPlanDraft(
                "Plano Inicial Vazio",
                "FCC",
                PlanOrigin.MANUAL,
                List.of()
        ));

        assertThat(plan.id()).isNotNull();
        assertThat(plan.status()).isEqualTo(PlanStatus.ATIVO);
        assertThat(plan.topics()).isEmpty();
    }

    @Test
    void shouldEnforceCanonicalDraftInvariants() {
        assertThatThrownBy(() -> new StudyPlanDraft(" ", "Cesgranrio", PlanOrigin.MANUAL, List.of()))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyPlanDraft("Plano", "", PlanOrigin.AI_GENERATED, List.of()))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyPlanDraft("Plano", "Cesgranrio", null, List.of()))
                .isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyTopicDraft(
                null, "Português", "Crase", TopicPriority.ALTA, 0, "Fazer questões", 50
        )).isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyTopicDraft(
                ParetoBlock.PRINCIPAL, "Português", "Crase", TopicPriority.ALTA, -1, "Fazer questões", 50
        )).isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyTopicDraft(
                ParetoBlock.PRINCIPAL, "Português", "Crase", TopicPriority.ALTA, 0, "Fazer questões", -5
        )).isInstanceOf(DomainValidationException.class);

        assertThatThrownBy(() -> new StudyTopicDraft(
                ParetoBlock.PRINCIPAL, "Português", "Crase", TopicPriority.ALTA, 0, "   ", 50
        )).isInstanceOf(DomainValidationException.class);
    }

    private static final class InMemoryPlanRepository implements StudyPlanRepositoryPort {
        private final Map<UUID, StudyPlan> store = new HashMap<>();

        @Override
        public StudyPlan save(StudyPlan plan) {
            store.put(plan.id(), plan);
            return plan;
        }

        @Override
        public Optional<StudyPlan> findById(UUID planId) {
            return Optional.ofNullable(store.get(planId));
        }

        @Override
        public List<StudyPlan> findAllOrderByCreatedAtDesc() {
            return store.values().stream()
                    .sorted(Comparator.comparing(StudyPlan::createdAt).reversed())
                    .toList();
        }

        @Override
        public List<StudyPlan> findByStatusOrderByCreatedAtDesc(PlanStatus status) {
            return store.values().stream()
                    .filter(p -> p.status() == status)
                    .sorted(Comparator.comparing(StudyPlan::createdAt).reversed())
                    .toList();
        }

        @Override
        public boolean existsById(UUID planId) {
            return store.containsKey(planId);
        }

        @Override
        public boolean hasExecutionHistory(UUID planId) {
            return false;
        }

        @Override
        public void deleteById(UUID planId) {
            store.remove(planId);
        }
    }

    private static final class InMemoryTopicRepository implements StudyTopicRepositoryPort {
        private final Map<UUID, StudyTopic> store = new HashMap<>();

        @Override
        public StudyTopic save(StudyTopic topic) {
            store.put(topic.id(), topic);
            return topic;
        }

        @Override
        public List<StudyTopic> saveAll(List<StudyTopic> topics) {
            List<StudyTopic> saved = new ArrayList<>();
            for (StudyTopic topic : topics) {
                store.put(topic.id(), topic);
                saved.add(topic);
            }
            return saved;
        }

        @Override
        public Optional<StudyTopic> findById(UUID topicId) {
            return Optional.ofNullable(store.get(topicId));
        }

        @Override
        public List<StudyTopic> findByPlanId(UUID planId) {
            return store.values().stream()
                    .filter(t -> t.planId().equals(planId))
                    .toList();
        }

        @Override
        public List<StudyTopic> findByPlanIdAndBlock(UUID planId, ParetoBlock block) {
            return store.values().stream()
                    .filter(t -> t.planId().equals(planId) && t.block() == block)
                    .toList();
        }

        @Override
        public int findMaxDisplayOrder(UUID planId, ParetoBlock block) {
            return findByPlanIdAndBlock(planId, block).stream()
                    .mapToInt(StudyTopic::displayOrder)
                    .max()
                    .orElse(-1);
        }

        @Override
        public boolean hasExecutionHistory(UUID topicId) {
            return false;
        }

        @Override
        public Map<UUID, TopicExecutionSummary> findExecutionSummariesByPlanId(UUID planId) {
            return Map.of();
        }

        @Override
        public TopicExecutionSummary findExecutionSummaryByTopicId(UUID topicId) {
            return TopicExecutionSummary.empty(topicId);
        }

        @Override
        public void deleteById(UUID topicId) {
            store.remove(topicId);
        }
    }
}

