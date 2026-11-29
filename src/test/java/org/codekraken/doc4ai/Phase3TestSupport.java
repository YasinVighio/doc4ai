package org.codekraken.doc4ai;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/** Shared fixture for Phase 3: Phase 2 services plus a controllable clock. */
@Import(Phase3TestSupport.ClockConfig.class)
public abstract class Phase3TestSupport extends Phase2TestSupport {

    protected static final Instant NOW = Instant.parse("2030-01-01T12:00:00Z");

    @Autowired
    protected MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.setInstant(NOW);
    }

    @TestConfiguration
    static class ClockConfig {

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW);
        }
    }
}
