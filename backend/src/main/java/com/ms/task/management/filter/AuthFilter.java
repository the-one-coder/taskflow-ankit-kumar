package com.ms.task.management.filter;

import com.ms.task.management.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * JWT authentication filter. Runs once per request.
 *
 * Bypass list (no JWT required):
 *   POST  /auth/register         (getServletPath → /auth/register)
 *   POST  /auth/login            (getServletPath → /auth/login)
 *   ANY   /api/v1/actuator/**   (getServletPath → /actuator/**)
 *
 * Path matching uses {@link HttpServletRequest#getServletPath()} rather than
 * {@link HttpServletRequest#getRequestURI()} so that the check is
 * context-path-agnostic. {@code getRequestURI()} includes the context prefix
 * (e.g. {@code /api/v1/auth/register}), which would break simple string
 * equality against {@code /auth/register}. {@code getServletPath()} always
 * returns the path relative to the servlet root, regardless of what
 * {@code server.servlet.context-path} is set to.
 *
 * On valid JWT: publishes userId and email into MDC so that:
 *   - Logback can include them in every log line automatically.
 *   - AuthContext can expose them to the service layer without parameter drilling.
 *
 * IMPORTANT: MDC is thread-local. The AsyncConfig TaskDecorator copies the MDC
 * snapshot to the executor thread before the Callable body runs, so AuthContext
 * works correctly inside Callable lambdas.
 *
 * On missing/invalid JWT: responds 401 immediately (MDC is never populated).
 */
@Slf4j
@RequiredArgsConstructor
public class AuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        if (isPublicPath(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = extractBearerToken(request);
        if (token == null || !jwtUtil.validateToken(token)) {
            sendUnauthorized(response);
            return;
        }

        UUID userId = jwtUtil.extractUserId(token);
        String email  = jwtUtil.extractEmail(token);

        // Publish to MDC — available in logs and via AuthContext throughout the request.
        MDC.put("userId", userId.toString());
        MDC.put("email", email);

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Always clear MDC so reused Tomcat/executor threads start clean.
            MDC.clear();
        }
    }

    private boolean isPublicPath(HttpServletRequest request) {
        // getServletPath() strips the context-path prefix (e.g. /api/v1) so
        // these checks work regardless of the configured context-path.
        String path   = request.getServletPath();
        String method = request.getMethod();
        return (method.equalsIgnoreCase("POST") && path.equals("/auth/register"))
            || (method.equalsIgnoreCase("POST") && path.equals("/auth/login"))
            || path.startsWith("/actuator");
    }

    /** Extracts the raw token from "Authorization: Bearer <token>". Returns null if absent/malformed. */
    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    private void sendUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"unauthorized\"}");
    }
}
