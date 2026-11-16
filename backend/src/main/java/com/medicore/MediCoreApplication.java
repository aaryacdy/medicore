package com.medicore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the MediCore REST API.
 *
 * <p>{@code @ConfigurationPropertiesScan} finds our type-safe configuration records
 * (for example {@link com.medicore.config.JwtProperties}).</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MediCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediCoreApplication.class, args);
    }
}
