package com.ms.task.management.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Global fixed-window rate limiter. Counts all requests in a rolling 60-second window.
 * When the count exceeds the configured limit, responds with 429 Too Many Requests.
 *
 * Thread-safety: the window reset uses a compare-and-set (CAS) pattern to prevent
 * the race condition where two threads concurrently pass the expiry check and both
 * reset the window — which would either silently double the window duration or
 * allow an extra burst of traffic through at the boundary.
 *
 * The CAS ensures only one thread wins the reset; all others see the new window start
 * time and proceed normally. requestCount is reset to 0 after windowStartMs is
 * updated atomically, which is acceptable: at worst one or two extra requests slip
 * through during the tiny gap — far preferable to the alternative of losing the window.
 *
 * Known limitation: in-memory — not shared across multiple application instances.
 * A distributed Redis-backed implementation using Lua scripts (for atomicity) is
 * the recommended upgrade for multi-node deployments.
 */
@Slf4j
public class RateLimitFilter implements Filter {

    private final int maxRequestsPerMinute;
    private final AtomicInteger requestCount  = new AtomicInteger(0);
    private final AtomicLong   windowStartMs  = new AtomicLong(System.currentTimeMillis());

    public RateLimitFilter(int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        resetWindowIfExpired();

        if (requestCount.incrementAndGet() > maxRequestsPerMinute) {
            HttpServletResponse httpResponse = (HttpServletResponse) response;
            httpResponse.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write("{\"error\":\"rate limit exceeded\"}");
            log.warn("Rate limit exceeded — returning 429");
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * Resets the counter if 60 seconds have elapsed since the window started.
     *
     * Uses {@link AtomicLong#compareAndSet} so that exactly one thread wins the
     * reset race when multiple threads hit this simultaneously at the boundary.
     * Any thread that loses the CAS sees the updated windowStartMs on its next read
     * and skips the reset — no double-reset, no lost window.
     */
    private void resetWindowIfExpired() {
        long now         = System.currentTimeMillis();
        long windowStart = windowStartMs.get();

        if (now - windowStart >= 60_000L && windowStartMs.compareAndSet(windowStart, now)) {
            // CAS succeeded — this thread is the sole reset winner
            requestCount.set(0);
        }
    }
}
