package com.cursocron.infrastructure.config;

import com.cursocron.domain.kpi.DefaultParetoKpiCalculator;
import com.cursocron.domain.kpi.ParetoKpiCalculator;
import com.cursocron.domain.schedule.CyclicScheduleEngine;
import com.cursocron.domain.schedule.DefaultCyclicScheduleEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class DomainBeanConfig {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public CyclicScheduleEngine cyclicScheduleEngine(Clock clock) {
        return new DefaultCyclicScheduleEngine(clock);
    }

    @Bean
    public ParetoKpiCalculator paretoKpiCalculator() {
        return new DefaultParetoKpiCalculator();
    }
}
