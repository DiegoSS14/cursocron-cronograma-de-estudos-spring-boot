package com.cursocron.interfaces.rest;

import com.cursocron.application.usecase.StudyTopicManagementService;
import com.cursocron.interfaces.rest.dto.ArchiveTopicRequest;
import com.cursocron.interfaces.rest.dto.CreateTopicRequest;
import com.cursocron.interfaces.rest.dto.ReorderTopicsRequest;
import com.cursocron.interfaces.rest.dto.StudyTopicResponse;
import com.cursocron.interfaces.rest.dto.UpdateTopicRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TopicController {

    private final StudyTopicManagementService topicService;

    public TopicController(StudyTopicManagementService topicService) {
        this.topicService = topicService;
    }

    @PostMapping("/plans/{planId}/topics")
    @ResponseStatus(HttpStatus.CREATED)
    public StudyTopicResponse addTopic(
            @PathVariable UUID planId,
            @Valid @RequestBody CreateTopicRequest req
    ) {
        var created = topicService.createTopic(
                planId,
                req.block(),
                req.subject(),
                req.title(),
                req.priority(),
                req.displayOrder(),
                req.recommendedAction(),
                req.questionGoal()
        );
        return StudyTopicResponse.from(created);
    }

    @PatchMapping("/plans/{planId}/topics/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderTopics(
            @PathVariable UUID planId,
            @Valid @RequestBody ReorderTopicsRequest req
    ) {
        topicService.reorderTopics(planId, req.block(), req.orderedTopicIds());
    }

    @PutMapping("/topics/{topicId}")
    public StudyTopicResponse editTopic(
            @PathVariable UUID topicId,
            @Valid @RequestBody UpdateTopicRequest req
    ) {
        var updated = topicService.updateTopic(
                topicId,
                req.block(),
                req.subject(),
                req.title(),
                req.priority(),
                req.displayOrder(),
                req.recommendedAction(),
                req.questionGoal(),
                req.status()
        );
        return StudyTopicResponse.from(updated);
    }

    @PatchMapping("/topics/{topicId}/archive")
    public StudyTopicResponse setArchived(
            @PathVariable UUID topicId,
            @Valid @RequestBody ArchiveTopicRequest req
    ) {
        var updated = topicService.archiveTopic(topicId, req.archived());
        return StudyTopicResponse.from(updated);
    }

    @DeleteMapping("/topics/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTopic(@PathVariable UUID topicId) {
        topicService.deleteTopic(topicId);
    }
}

