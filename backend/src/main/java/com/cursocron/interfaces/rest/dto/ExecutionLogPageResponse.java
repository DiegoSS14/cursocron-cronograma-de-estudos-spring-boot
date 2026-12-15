package com.cursocron.interfaces.rest.dto;

import com.cursocron.application.port.StudyExecutionLogRepositoryPort.ExecutionLogPage;

import java.util.List;

public record ExecutionLogPageResponse(
        List<ExecutionLogResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static ExecutionLogPageResponse from(ExecutionLogPage logPage) {
        return new ExecutionLogPageResponse(
                logPage.items().stream().map(ExecutionLogResponse::from).toList(),
                logPage.page(),
                logPage.size(),
                logPage.totalElements(),
                logPage.totalPages()
        );
    }
}
