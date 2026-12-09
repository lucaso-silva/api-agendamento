package com.lucas.agendamento.infra.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

@TestConfiguration
public class ClockTestConfig {

    @Bean
    @Primary
    public Clock testClock(){
        return Clock.fixed(Instant.parse("2026-12-08T13:00:00Z"), ZoneId.of("America/Recife"));
    }
}
