package com.ms.task.management.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Provides a BCryptPasswordEncoder bean at cost 12.
 * Separated from AuthServiceImpl to avoid circular dependency:
 * AuthServiceImpl → PasswordEncoder → (nothing circular here, but kept separate for clarity).
 *
 * Note: We use spring-security-crypto only — NOT the full Spring Security framework.
 * spring-boot-starter-web transitively includes it.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
