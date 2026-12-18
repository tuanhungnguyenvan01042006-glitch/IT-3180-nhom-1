package vn.bluemoon.account;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.function.LongSupplier;
import org.springframework.stereotype.Component;

@Component
class LoginAttemptLimiter {
    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW_DURATION = Duration.ofMinutes(15);
    private static final int MAX_TRACKED_NUMBERS = 10_000;
    private static final long WINDOW_NANOS = WINDOW_DURATION.toNanos();

    private final LongSupplier nanoTime;
    private final LinkedHashMap<String, Window> windows = new LinkedHashMap<>();

    LoginAttemptLimiter() {
        this(System::nanoTime);
    }

    LoginAttemptLimiter(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    // Only unknown numbers use this store. An active window is never evicted to admit another number.
    synchronized boolean reserve(String phoneNumber) {
        long now = nanoTime.getAsLong();
        releaseExpired(now);
        Window window = windows.get(phoneNumber);
        if (window == null) {
            if (windows.size() >= MAX_TRACKED_NUMBERS) return false;
            window = new Window(now);
            windows.put(phoneNumber, window);
        }
        if (window.attempts >= MAX_ATTEMPTS) return false;
        window.attempts++;
        return true;
    }

    synchronized boolean isFull() {
        releaseExpired(nanoTime.getAsLong());
        return windows.size() == MAX_TRACKED_NUMBERS;
    }

    private void releaseExpired(long now) {
        while (!windows.isEmpty() && now - windows.firstEntry().getValue().started >= WINDOW_NANOS) {
            windows.pollFirstEntry();
        }
    }

    private static final class Window {
        private final long started;
        private int attempts;

        private Window(long started) {
            this.started = started;
        }
    }
}
