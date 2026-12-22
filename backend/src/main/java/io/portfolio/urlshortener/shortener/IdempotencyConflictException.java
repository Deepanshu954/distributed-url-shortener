package io.portfolio.urlshortener.shortener;

/** The Idempotency-Key cannot be honoured: 422 for a different request, 409 while the first one runs. */
public class IdempotencyConflictException extends RuntimeException {

    private final boolean retryable;

    private IdempotencyConflictException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public static IdempotencyConflictException differentRequest() {
        return new IdempotencyConflictException("Idempotency-Key was already used for a different request", false);
    }

    public static IdempotencyConflictException stillRunning() {
        return new IdempotencyConflictException("a request with this Idempotency-Key is still running; retry shortly", true);
    }

    /** True if the same request may succeed a moment later. */
    public boolean isRetryable() {
        return retryable;
    }
}
