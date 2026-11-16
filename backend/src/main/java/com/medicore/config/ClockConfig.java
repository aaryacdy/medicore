package com.medicore.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes a {@link Clock} bean so that "now" can be controlled in tests.
 * Services call {@code LocalDate.now(clock)} instead of {@code LocalDate.now()}.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${medicore.time-zone:Europe/London}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
