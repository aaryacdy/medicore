package com.medicore.support;

import com.medicore.config.JwtProperties;
import com.medicore.security.JsonSecurityErrorHandler;
import com.medicore.security.JwtConfig;
import com.medicore.security.SecurityConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * {@code @WebMvcTest} only loads the web layer. This pulls in our REAL security rules
 * (SecurityConfig + JWT beans) so the controller tests also prove 401/403 behaviour.
 */
@TestConfiguration
@EnableConfigurationProperties(JwtProperties.class)
@Import({SecurityConfig.class, JwtConfig.class, JsonSecurityErrorHandler.class})
public class WebMvcSecurityTestConfig {
}
