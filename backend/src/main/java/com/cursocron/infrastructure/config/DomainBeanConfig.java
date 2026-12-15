package com.cursocron.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class DomainBeanConfig {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }
}

