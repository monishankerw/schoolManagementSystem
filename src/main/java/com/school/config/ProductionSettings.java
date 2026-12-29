package com.school.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * Stops the {@code prod} profile before it connects to anything while a required setting is missing. Without this, Spring
 * would use the text <code>${APP_BASE_URL}</code> itself as the value, for example in links of emails.
 */
@Configuration(proxyBeanMethods = false)
@Profile("prod")
public class ProductionSettings {

    static final List<String> REQUIRED = List.of("DB_URL", "DB_USERNAME", "DB_PASSWORD", "APP_BASE_URL", "JWT_SECRET");

    @Bean
    static BeanFactoryPostProcessor requiredSettings(Environment environment) {
        return factory -> check(environment);
    }

    /** Names what is missing, never a value. */
    static void check(Environment environment) {
        List<String> missing = REQUIRED.stream().filter(name -> {
            String value = environment.getProperty(name);
            return value == null || value.isBlank();
        }).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("The prod profile needs these settings: " + String.join(", ", missing));
        }
    }
}
