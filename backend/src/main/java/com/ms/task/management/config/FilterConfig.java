package com.ms.task.management.config;

import com.ms.task.management.filter.AuthFilter;
import com.ms.task.management.filter.CorrelationIdFilter;
import com.ms.task.management.filter.RateLimitFilter;
import com.ms.task.management.util.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers filters with explicit ordering so the filter chain executes as:
 *   Order 0: CorrelationIdFilter (adds correlation ID to MDC or rejects if missing)
 *   Order 1: RateLimitFilter  (fastest rejection — no DB/JWT work)
 *   Order 2: AuthFilter        (JWT validation)
 *
 * Both filters are constructed here (NOT annotated with @Component) so they
 * are registered exactly once via FilterRegistrationBean. Using @Component on
 * a filter AND a FilterRegistrationBean causes Spring Boot to register the
 * filter twice — once via component scan (covering all paths, bypassing any
 * URL-pattern restrictions) and once via the explicit registration. The
 * double-registration meant AuthFilter was intercepting /auth/register and
 * /auth/login through the auto-scanned instance, which had no public-path
 * bypass, causing every login and register request to return 401.
 */
@Configuration
public class FilterConfig {

    @Bean
    public CorrelationIdFilter correlationIdFilter() {
        return new CorrelationIdFilter();
    }

    @Bean
    public RateLimitFilter rateLimitFilter(
            @Value("${app.rate-limit.requests-per-minute}") int maxRequestsPerMinute) {
        return new RateLimitFilter(maxRequestsPerMinute);
    }

    @Bean
    public AuthFilter authFilter(JwtUtil jwtUtil) {
        return new AuthFilter(jwtUtil);
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilterRegistration(
            CorrelationIdFilter filter) {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/*");
        registration.setOrder(0);
        registration.setName("CorrelationIdFilter");
        return registration;
    }

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
            RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/*");
        registration.setOrder(1);
        registration.setName("RateLimitFilter");
        return registration;
    }

    @Bean
    public FilterRegistrationBean<AuthFilter> authFilterRegistration(AuthFilter filter) {
        FilterRegistrationBean<AuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/*");
        registration.setOrder(2);
        registration.setName("AuthFilter");
        return registration;
    }
}
