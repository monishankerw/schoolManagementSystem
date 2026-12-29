package com.school;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * SmartSchool ERP entry point. Packaged as an executable WAR so JSP views work both with
 * {@code java -jar} and when deployed to an external servlet container.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class SchoolApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(SchoolApplication.class, args);
    }

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(SchoolApplication.class);
    }
}
