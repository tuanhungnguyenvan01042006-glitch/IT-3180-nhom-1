package vn.bluemoon.account;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptLimiterTests {
    @Test
    void limitsConcurrentAttemptsAndExpiresTheWindow() throws Exception {
        var now = new AtomicLong();
        var limiter = new LoginAttemptLimiter(now::get);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var attempts = executor.<Boolean>invokeAll(java.util.Collections.nCopies(10, () -> limiter.reserve("fixture")));
            int accepted = 0;
            for (var attempt : attempts) {
                if (attempt.get()) accepted++;
            }
            assertEquals(5, accepted);
        }
        assertTrue(limiter.reserve("other fixture"));
        now.addAndGet(Duration.ofMinutes(15).toNanos() - 1);
        assertFalse(limiter.reserve("fixture"));
        now.incrementAndGet();
        assertTrue(limiter.reserve("fixture"));
    }

    @Test
    void fullStoreKeepsActiveWindowsAndReclaimsOnlyExpiredEntries() {
        var now = new AtomicLong();
        var limiter = new LoginAttemptLimiter(now::get);
        assertTrue(limiter.reserve("first"));
        now.addAndGet(Duration.ofMinutes(1).toNanos());
        for (int attempt = 0; attempt < 5; attempt++) assertTrue(limiter.reserve("target"));
        for (int index = 0; index < 9_998; index++) assertTrue(limiter.reserve("fixture-" + index));
        assertTrue(limiter.isFull());
        assertFalse(limiter.reserve("overflow"));
        assertFalse(limiter.reserve("target"));
        now.addAndGet(Duration.ofMinutes(14).toNanos());
        assertFalse(limiter.isFull());
        assertTrue(limiter.reserve("overflow"));
        assertTrue(limiter.isFull());
        assertFalse(limiter.reserve("first"));
        assertFalse(limiter.reserve("target"));
        now.addAndGet(Duration.ofMinutes(1).toNanos());
        assertTrue(limiter.reserve("target"));
    }
}
