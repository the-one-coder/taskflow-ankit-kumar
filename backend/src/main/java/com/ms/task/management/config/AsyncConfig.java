package com.ms.task.management.config;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Map;

/**
 * Configures Spring MVC async support for Callable<ResponseEntity<?>> controller methods.
 *
 * When a controller returns a Callable, Spring MVC:
 *   1. Returns the Callable immediately, freeing the Tomcat container thread.
 *   2. Submits the Callable to this TaskExecutor pool.
 *   3. Writes the HTTP response once the Callable completes.
 *
 * The TaskDecorator solves the MDC propagation problem: MDC is thread-local and does
 * NOT cross thread boundaries automatically. The decorator captures a snapshot of
 * the MDC on the submitting (Tomcat) thread and restores it on the executor thread
 * before the Callable body runs — making AuthContext.getUserId() work correctly inside
 * Callable lambdas without any HttpServletRequest parameter drilling.
 *
 * Pool sizes are configurable via application.properties.
 */
@EnableAsync
@Configuration
public class AsyncConfig implements WebMvcConfigurer {

    @Value("${app.async.core-pool-size}")
    private int corePoolSize;

    @Value("${app.async.max-pool-size}")
    private int maxPoolSize;

    @Value("${app.async.queue-capacity}")
    private int queueCapacity;

    @Value("${app.async.timeout-ms}")
    private long timeoutMs;

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("mvc-async-");

        // Propagate MDC from the Tomcat request thread → async executor thread.
        // Captured on controller method call (request thread); restored before Callable runs.
        executor.setTaskDecorator(runnable -> {
            Map<String, String> mdcSnapshot = MDC.getCopyOfContextMap();
            return () -> {
                try {
                    if (mdcSnapshot != null) {
                        MDC.setContextMap(mdcSnapshot);
                    }
                    runnable.run();
                } finally {
                    MDC.clear();
                }
            };
        });

        executor.initialize();

        configurer.setTaskExecutor(executor);
        configurer.setDefaultTimeout(timeoutMs);
    }
}
