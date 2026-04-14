package com.ms.task.management.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter that enforces and extracts the X-Correlation-ID header.
 * Runs first in the filter chain.
 */
@Slf4j
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String CORRELATION_ID_MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // Skip actuator endpoints completely
        if (isActuatorPath(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        String correlationId = request.getHeader(CORRELATION_ID_HEADER);

        // Header must be present
        if (correlationId == null || correlationId.trim().isEmpty()) {
            sendBadRequest(response, "missing required header: " + CORRELATION_ID_HEADER);
            return;
        }

        // Validate that it is a UUID string by attempting to parse it
        try {
            java.util.UUID.fromString(correlationId);
        } catch (IllegalArgumentException e) {
            sendBadRequest(response, "invalid format: " + CORRELATION_ID_HEADER + " must be a valid UUID string");
            return;
        }

        // Add to MDC context for logging
        MDC.put(CORRELATION_ID_MDC_KEY, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CORRELATION_ID_MDC_KEY);
        }
    }

    private boolean isActuatorPath(HttpServletRequest request) {
        String path = request.getServletPath();
        return path != null && path.startsWith("/actuator");
    }

    private void sendBadRequest(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType("application/json");
        response.getWriter().write(String.format("{\"error\":\"%s\"}", message));
    }
}
