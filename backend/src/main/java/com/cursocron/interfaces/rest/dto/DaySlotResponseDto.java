package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.usecase.CyclicScheduleManagementService.DaySlotDetailView;
import com.cursocron.domain.model.ParetoBlock;
import com.cursocron.domain.model.StudyTopic;
import com.cursocron.domain.model.TopicPriority;
import com.cursocron.domain.model.TopicStatus;

import java.time.format.DateTimeFormatter;
import java.util.UUID;

public record DaySlotResponseDto(
        int position,
        String startTime,
        String endTime,
        boolean crossesMidnight,
        TopicSummaryDto topic
) {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public record TopicSummaryDto(
            UUID id,
            String subject,
            String title,
            ParetoBlock block,
            TopicPriority priority,
            TopicStatus status,
            boolean eligibleForProjection
    ) {}

    public static DaySlotResponseDto from(DaySlotDetailView view) {
        StudyTopic t = view.topic();
        return new DaySlotResponseDto(
                view.position(),
                view.startTime().format(HH_MM),
                view.endTime().format(HH_MM),
                view.crossesMidnight(),
                new TopicSummaryDto(
                        t.id(),
                        t.subject(),
                        t.title(),
                        t.block(),
                        t.priority(),
                        t.status(),
                        view.eligibleForProjection()
                )
        );
    }
}

