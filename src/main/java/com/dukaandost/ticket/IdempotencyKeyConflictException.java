package com.dukaandost.ticket;

/**
 * The idempotency key was already used by this customer for a different message.
 * Returning the old ticket silently would lose the new complaint, so this is a client error (409).
 */
public class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException() {
        super("Idempotency key already used with a different message");
    }
}
