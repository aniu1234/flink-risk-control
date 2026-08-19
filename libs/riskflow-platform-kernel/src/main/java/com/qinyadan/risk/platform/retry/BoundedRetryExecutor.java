package com.qinyadan.risk.platform.retry;

/** Executes an operation with an explicit finite attempt boundary. */
public final class BoundedRetryExecutor {
    private final int maxAttempts;

    public BoundedRetryExecutor(int maxAttempts) {
        if (maxAttempts < 1 || maxAttempts > 10)
            throw new IllegalArgumentException("maxAttempts must be between 1 and 10");
        this.maxAttempts = maxAttempts;
    }

    public <T> T execute(CheckedSupplier<T> operation) throws Exception {
        Exception lastFailure = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return operation.get();
            } catch (Exception failure) {
                lastFailure = failure;
            }
        }
        throw lastFailure == null
                ? new IllegalStateException("operation failed without cause")
                : lastFailure;
    }

    @FunctionalInterface
    public interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
