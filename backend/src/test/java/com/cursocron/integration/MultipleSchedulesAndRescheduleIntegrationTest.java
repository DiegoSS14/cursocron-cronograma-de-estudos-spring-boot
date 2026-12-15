package com.cursocron.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MultipleSchedulesAndRescheduleIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("US2: Deve gerir múltiplos cronogramas simultâneos, virada de meia-noite, extensão lazy, edição de período com conflito, proteção 409 e impacto automático de DOMINADO")
    void shouldManageMultipleCyclicSchedulesPeriodConflictsHorizonExtensionAndDominatedReprojection() throws Exception {
        // 1. Create a plan with 3 PRINCIPAL topics and 1 BAIXO_RISCO topic
        String createPlanPayload = """
                {
                  "title": "Tribunal Federal — Analista TI",
                  "targetExam": "FCC",
                  "topics": [
                    {
                      "block": "PRINCIPAL",
                      "subject": "Engenharia de Software",
                      "title": "Arquitetura e APIs REST",
                      "priority": "ALTA",
                      "displayOrder": 0,
                      "recommendedAction": "30 questões FCC + resumo de erros",
                      "questionGoal": 120
                    },
                    {
                      "block": "PRINCIPAL",
                      "subject": "Banco de Dados",
                      "title": "SQL Avançado e Índices",
                      "priority": "ALTA",
                      "displayOrder": 1,
                      "recommendedAction": "25 questões SQL + consultas práticas",
                      "questionGoal": 100
                    },
                    {
                      "block": "PRINCIPAL",
                      "subject": "Segurança",
                      "title": "OWASP Top 10",
                      "priority": "MEDIA",
                      "displayOrder": 2,
                      "recommendedAction": "20 questões + checklist",
                      "questionGoal": 80
                    },
                    {
                      "block": "BAIXO_RISCO",
                      "subject": "Atualidades",
                      "title": "Governança Digital",
                      "priority": "BAIXA",
                      "displayOrder": 0,
                      "recommendedAction": "Consulta pontual",
                      "questionGoal": 20
                    }
                  ]
                }
                """;

        MvcResult planResult = mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPlanPayload))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode planNode = objectMapper.readTree(planResult.getResponse().getContentAsString());
        String planId = planNode.get("id").asText();
        String topicAId = planNode.get("principalTopics").get(0).get("id").asText();
        String topicBId = planNode.get("principalTopics").get(1).get("id").asText();
        String topicCId = planNode.get("principalTopics").get(2).get("id").asText();

        // Use a future Monday anchor so all projected dates are >= LocalDate.now()
        LocalDate baseMonday = LocalDate.now().plusDays(14);
        while (baseMonday.getDayOfWeek().getValue() != 1) {
            baseMonday = baseMonday.plusDays(1);
        }
        LocalDate blockedWednesday = baseMonday.plusDays(2);

        // 2. Create Schedule 1 ("Turno Manhã") with projectionHorizonDays = 14 and BLOCKED Wednesday
        String morningSchedulePayload = """
                {
                  "planId": "%s",
                  "name": "Turno Manhã — Núcleo 80/20",
                  "startDate": "%s",
                  "timezone": "America/Sao_Paulo",
                  "availableDaysOfWeek": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
                  "slotsPerDay": 1,
                  "slotWindows": [
                    { "slotIndex": 0, "startTime": "07:00", "endTime": "08:30", "crossesMidnight": false }
                  ],
                  "cycleTopicIds": ["%s", "%s", "%s"],
                  "calendarExceptions": [
                    { "exceptionDate": "%s", "exceptionType": "BLOCKED", "reason": "Consulta médica" }
                  ],
                  "projectionHorizonDays": 14
                }
                """.formatted(planId, baseMonday, topicAId, topicBId, topicCId, blockedWednesday);

        MvcResult morningRes = mockMvc.perform(post("/api/v1/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(morningSchedulePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Turno Manhã — Núcleo 80/20")))
                .andExpect(jsonPath("$.status", is("ATIVO")))
                .andExpect(jsonPath("$.activeSlotsCount", is(3)))
                .andExpect(jsonPath("$.cycleSlots", hasSize(3)))
                .andExpect(jsonPath("$.calendarExceptions", hasSize(1)))
                .andReturn();

        String morningScheduleId = objectMapper.readTree(morningRes.getResponse().getContentAsString())
                .get("id").asText();

        // 3. Create Schedule 2 ("Turno Madrugada") simultaneously on same plan with crossesMidnight = true (23:00-00:30)
        String nightSchedulePayload = """
                {
                  "planId": "%s",
                  "name": "Turno Noite — Revisão Cruzando Meia-Noite",
                  "startDate": "%s",
                  "timezone": "America/Sao_Paulo",
                  "availableDaysOfWeek": ["MONDAY", "WEDNESDAY", "FRIDAY"],
                  "slotsPerDay": 1,
                  "slotWindows": [
                    { "slotIndex": 0, "startTime": "23:00", "endTime": "00:30", "crossesMidnight": true }
                  ],
                  "cycleTopicIds": ["%s", "%s"],
                  "projectionHorizonDays": 14
                }
                """.formatted(planId, baseMonday, topicBId, topicCId);

        MvcResult nightRes = mockMvc.perform(post("/api/v1/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nightSchedulePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slotWindows[0].crossesMidnight", is(true)))
                .andReturn();

        String nightScheduleId = objectMapper.readTree(nightRes.getResponse().getContentAsString())
                .get("id").asText();

        // 4. GET /schedules lists both simultaneous schedules
        mockMvc.perform(get("/api/v1/schedules").param("planId", planId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // 5. GET /sessions for first week verifies BLOCKED exception on morning & crossesMidnight on night
        MvcResult firstWeekRes = mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.plusDays(6).toString())
                        .param("planId", planId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode firstWeekSessions = objectMapper.readTree(firstWeekRes.getResponse().getContentAsString());
        List<JsonNode> morningFirstWeek = new ArrayList<>();
        List<JsonNode> nightFirstWeek = new ArrayList<>();
        for (JsonNode s : firstWeekSessions) {
            if (morningScheduleId.equals(s.get("scheduleId").asText())) {
                morningFirstWeek.add(s);
            } else if (nightScheduleId.equals(s.get("scheduleId").asText())) {
                nightFirstWeek.add(s);
            }
        }
        // Morning has Mon, Tue, Thu, Fri (Wed is BLOCKED) -> 4 sessions
        assertThat(morningFirstWeek).hasSize(4);
        assertThat(morningFirstWeek)
                .noneMatch(s -> blockedWednesday.toString().equals(s.get("scheduledDate").asText()));
        // Night has Mon, Wed, Fri -> 3 sessions, each crossing midnight (end > start, next calendar day in America/Sao_Paulo)
        assertThat(nightFirstWeek).hasSize(3);
        java.time.ZoneId saoPaulo = java.time.ZoneId.of("America/Sao_Paulo");
        OffsetDateTime nightStart = OffsetDateTime.parse(nightFirstWeek.getFirst().get("plannedStartAt").asText());
        OffsetDateTime nightEnd = OffsetDateTime.parse(nightFirstWeek.getFirst().get("plannedEndAt").asText());
        assertThat(nightEnd).isAfter(nightStart);
        assertThat(nightStart.atZoneSameInstant(saoPaulo).toLocalDate()).isEqualTo(baseMonday);
        assertThat(nightEnd.atZoneSameInstant(saoPaulo).toLocalDate()).isEqualTo(baseMonday.plusDays(1));

        // 6. Lazy horizon extension: query day +35 (beyond initial 14-day horizon) -> automatically projects!
        LocalDate farFrom = baseMonday.plusDays(28);
        LocalDate farTo = baseMonday.plusDays(35);
        mockMvc.perform(get("/api/v1/sessions")
                        .param("from", farFrom.toString())
                        .param("to", farTo.toString())
                        .param("scheduleId", morningScheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(4)));

        // 7. PATCH /sessions/{id}/period: invalid end <= start returns 400 ProblemDetail
        String morningMonSessionId = morningFirstWeek.getFirst().get("id").asText();
        String nightMonSessionId = nightFirstWeek.getFirst().get("id").asText();
        String morningMonStart = morningFirstWeek.getFirst().get("plannedStartAt").asText();

        String invalidPeriodPayload = """
                {
                  "plannedStartAt": "%s",
                  "plannedEndAt": "%s"
                }
                """.formatted(morningMonStart, morningMonStart);

        mockMvc.perform(patch("/api/v1/sessions/{sessionId}/period", morningMonSessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPeriodPayload))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 8. PATCH /sessions/{id}/period: move nightMon session to overlap morningMon (07:30-09:00) -> hasTimeConflict=true without losing events
        OffsetDateTime morningStartDt = OffsetDateTime.parse(morningMonStart);
        OffsetDateTime overlappingStart = morningStartDt.plusMinutes(30);
        OffsetDateTime overlappingEnd = morningStartDt.plusMinutes(120);

        String conflictPeriodPayload = """
                {
                  "plannedStartAt": "%s",
                  "plannedEndAt": "%s"
                }
                """.formatted(overlappingStart, overlappingEnd);

        mockMvc.perform(patch("/api/v1/sessions/{sessionId}/period", nightMonSessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conflictPeriodPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasTimeConflict", is(true)))
                .andExpect(jsonPath("$.conflictingSessionIds[0]", is(morningMonSessionId)));

        // Verify GET /sessions also flags BOTH sessions with hasTimeConflict=true and preserves both
        MvcResult conflictDayRes = mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.toString())
                        .param("planId", planId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();

        JsonNode conflictDaySessions = objectMapper.readTree(conflictDayRes.getResponse().getContentAsString());
        assertThat(conflictDaySessions.get(0).get("hasTimeConflict").asBoolean()).isTrue();
        assertThat(conflictDaySessions.get(1).get("hasTimeConflict").asBoolean()).isTrue();

        // 9. PUT /schedules/{id}: reorder morning cycle [C, B, A] and verify ONLY morning future PENDENTE changes (night untouched)
        String updateMorningPayload = """
                {
                  "name": "Turno Manhã — Reordenado",
                  "startDate": "%s",
                  "timezone": "America/Sao_Paulo",
                  "availableDaysOfWeek": ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"],
                  "slotsPerDay": 1,
                  "slotWindows": [
                    { "slotIndex": 0, "startTime": "07:00", "endTime": "08:30", "crossesMidnight": false }
                  ],
                  "cycleTopicIds": ["%s", "%s", "%s"],
                  "calendarExceptions": [],
                  "projectionHorizonDays": 14,
                  "referenceDate": "%s"
                }
                """.formatted(baseMonday, topicCId, topicBId, topicAId, baseMonday);

        mockMvc.perform(put("/api/v1/schedules/{scheduleId}", morningScheduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateMorningPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Turno Manhã — Reordenado")))
                .andExpect(jsonPath("$.cycleSlots[0].topicId", is(topicCId)));

        mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.toString())
                        .param("scheduleId", morningScheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topicId", is(topicCId)));

        // Night schedule session on baseMonday is still intact with its manually edited start time
        mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.toString())
                        .param("scheduleId", nightScheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id", is(nightMonSessionId)));

        // 10. Impact of marking topicC as DOMINADO via PUT /topics/{topicId} -> auto-removed from future projections!
        String dominateTopicCPayload = """
                {
                  "block": "PRINCIPAL",
                  "subject": "Segurança",
                  "title": "OWASP Top 10",
                  "priority": "MEDIA",
                  "displayOrder": 2,
                  "recommendedAction": "20 questões + checklist",
                  "questionGoal": 80,
                  "status": "DOMINADO"
                }
                """;

        mockMvc.perform(put("/api/v1/topics/{topicId}", topicCId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dominateTopicCPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DOMINADO")));

        MvcResult afterDominatedRes = mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.plusDays(10).toString())
                        .param("planId", planId))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode afterDominatedSessions = objectMapper.readTree(afterDominatedRes.getResponse().getContentAsString());
        assertThat(afterDominatedSessions.size()).isGreaterThan(0);
        for (JsonNode s : afterDominatedSessions) {
            assertThat(s.get("topicId").asText()).isNotEqualTo(topicCId);
        }

        // Verify GET /schedules/{id} reflects eligibleForProjection=false and activeSlotsCount=2
        mockMvc.perform(get("/api/v1/schedules/{scheduleId}", morningScheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSlotsCount", is(2)))
                .andExpect(jsonPath("$.cycleSlots[0].eligibleForProjection", is(false)));

        // 11. PATCH /schedules/{id}/status -> PAUSADO hides pending sessions by default, visible when includePausedSchedules=true
        mockMvc.perform(patch("/api/v1/schedules/{scheduleId}/status", nightScheduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"PAUSADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PAUSADO")));

        mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.plusDays(6).toString())
                        .param("scheduleId", nightScheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.plusDays(6).toString())
                        .param("scheduleId", nightScheduleId)
                        .param("includePausedSchedules", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(1)));

        // 12. DELETE /schedules/{id} without history succeeds (204 No Content)
        mockMvc.perform(delete("/api/v1/schedules/{scheduleId}", nightScheduleId))
                .andExpect(status().isNoContent());

        // 13. Historical protection (409 Conflict) on DELETE /schedules/{id} and PATCH /sessions/{id}/period for terminal session
        MvcResult morningSessionLookup = mockMvc.perform(get("/api/v1/sessions")
                        .param("from", baseMonday.toString())
                        .param("to", baseMonday.plusDays(6).toString())
                        .param("scheduleId", morningScheduleId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode morningFirstSession = objectMapper.readTree(morningSessionLookup.getResponse().getContentAsString()).get(0);
        UUID closedSessionId = UUID.fromString(morningFirstSession.get("id").asText());
        UUID closedTopicId = UUID.fromString(morningFirstSession.get("topicId").asText());
        Instant now = Instant.now();

        jdbcTemplate.update(
                "UPDATE scheduled_sessions SET status = 'CONCLUIDO' WHERE id = ?",
                closedSessionId
        );
        jdbcTemplate.update(
                """
                INSERT INTO study_execution_logs (
                    id, plan_id, schedule_id, scheduled_session_id, topic_id,
                    topic_subject_snapshot, topic_title_snapshot, topic_block_snapshot,
                    schedule_name_snapshot, execution_source,
                    planned_start_at, planned_end_at, actual_start_at, actual_end_at,
                    recorded_at, outcome, questions_done, questions_correct,
                    reschedule_strategy, resulting_topic_status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PRINCIPAL', ?, 'SCHEDULED_SESSION', ?, ?, ?, ?, ?, 'CONCLUIDO', 25, 20, NULL, 'EM_ANDAMENTO')
                """,
                UUID.randomUUID(),
                UUID.fromString(planId),
                UUID.fromString(morningScheduleId),
                closedSessionId,
                closedTopicId,
                "Banco de Dados",
                "SQL Avançado e Índices",
                "Turno Manhã — Reordenado",
                Timestamp.from(now.minusSeconds(3600)),
                Timestamp.from(now),
                Timestamp.from(now.minusSeconds(3600)),
                Timestamp.from(now),
                Timestamp.from(now)
        );

        // Editing period of terminal session -> 409 Conflict
        mockMvc.perform(patch("/api/v1/sessions/{sessionId}/period", closedSessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "plannedStartAt": "2026-12-20T09:00:00-03:00",
                                  "plannedEndAt": "2026-12-20T10:00:00-03:00"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code", is("HISTORICAL_DATA_PROTECTED")));

        // Deleting schedule with execution history -> 409 Conflict
        mockMvc.perform(delete("/api/v1/schedules/{scheduleId}", morningScheduleId))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code", is("HISTORICAL_DATA_PROTECTED")));

        // Archiving schedule removes future PENDENTE sessions while preserving CONCLUIDO session
        mockMvc.perform(patch("/api/v1/schedules/{scheduleId}/status", morningScheduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ARQUIVADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ARQUIVADO")));

        Integer remainingPending = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scheduled_sessions WHERE schedule_id = ? AND status = 'PENDENTE'",
                Integer.class,
                UUID.fromString(morningScheduleId)
        );
        Integer remainingCompleted = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scheduled_sessions WHERE schedule_id = ? AND status = 'CONCLUIDO'",
                Integer.class,
                UUID.fromString(morningScheduleId)
        );
        assertThat(remainingPending).isEqualTo(0);
        assertThat(remainingCompleted).isEqualTo(1);
    }
}
