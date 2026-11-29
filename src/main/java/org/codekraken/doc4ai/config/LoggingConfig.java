package org.codekraken.doc4ai.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Central logging configuration. Application code must never log passwords, tokens or database credentials.
 */
@Configuration
class LoggingConfig {

    private static final String APPLICATION_PACKAGE = "org.codekraken.doc4ai";

    @Bean
    InitializingBean applicationLogLevel(LoggingSystem loggingSystem) {
        return () -> loggingSystem.setLogLevel(APPLICATION_PACKAGE, LogLevel.INFO);
    }
}
