package dev.cockpit.api;

import dev.cockpit.api.shared.Zones;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.system(Zones.PARIS);
    }
}
