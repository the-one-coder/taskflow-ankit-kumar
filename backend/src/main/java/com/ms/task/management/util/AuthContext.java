package com.ms.task.management.util;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Provides static accessors for the authenticated user's identity, which is
 * stored in MDC by AuthFilter and propagated to async executor threads by the
 * TaskDecorator in AsyncConfig.
 *
 * Only callable in authenticated contexts (i.e. after AuthFilter has run and
 * before the response is committed). Public paths (register, login, actuator)
 * will have an empty MDC and must not call getUserId().
 */
public final class AuthContext {

    public static final String KEY_USER_ID = "userId";
    public static final String KEY_EMAIL   = "email";

    private AuthContext() {}

    /** Returns the authenticated user's UUID. Throws if called outside an authenticated context. */
    public static UUID getUserId() {
        String id = MDC.get(KEY_USER_ID);
        if (id == null) {
            throw new IllegalStateException(
                    "AuthContext.getUserId() called outside an authenticated request context");
        }
        return UUID.fromString(id);
    }

    /** Returns the authenticated user's email, or null on public paths. */
    public static String getEmail() {
        return MDC.get(KEY_EMAIL);
    }
}
