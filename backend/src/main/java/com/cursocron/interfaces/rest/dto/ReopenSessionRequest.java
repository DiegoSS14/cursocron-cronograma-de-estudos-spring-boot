package com.cursocron.interfaces.rest.dto;

import java.time.LocalDate;

public record ReopenSessionRequest(
        LocalDate referenceDate
) {}
