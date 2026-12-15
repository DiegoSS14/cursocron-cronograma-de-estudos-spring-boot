package com.cursocron.interfaces.rest.dto;

import jakarta.validation.constraints.NotNull;

public record ArchiveTopicRequest(
        @NotNull(message = "Campo archived é obrigatório.")
        Boolean archived
) {}

