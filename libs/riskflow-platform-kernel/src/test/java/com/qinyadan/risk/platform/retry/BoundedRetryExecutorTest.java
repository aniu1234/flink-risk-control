package com.qinyadan.risk.platform.retry;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class BoundedRetryExecutorTest {
    @Test void succeedsWithinBoundary() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        String result = new BoundedRetryExecutor(3).execute(() -> {
            if (attempts.incrementAndGet() < 3) throw new IllegalStateException("retry");
            return "ok";
        });
        assertEquals("ok", result);
        assertEquals(3, attempts.get());
    }

    @Test void stopsAtBoundary() {
        AtomicInteger attempts = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> new BoundedRetryExecutor(2).execute(() -> {
            attempts.incrementAndGet(); throw new IllegalStateException("failed");
        }));
        assertEquals(2, attempts.get());
    }
}
