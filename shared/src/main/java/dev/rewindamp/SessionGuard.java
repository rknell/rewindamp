package dev.rewindamp;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** One guard per sign-in. Only clients that register a handler opt into invalidation. */
final class SessionGuard {
    private final AtomicBoolean expired = new AtomicBoolean();
    private volatile Runnable handler;

    void onExpired(Runnable handler) { this.handler = handler; }

    void check() throws IOException {
        if (expired.get()) throw new IOException("Session expired. Please sign in again.");
    }

    int observe(int status) {
        Runnable notify = handler;
        if (status == 401 && notify != null && expired.compareAndSet(false, true)) notify.run();
        return status;
    }
}
