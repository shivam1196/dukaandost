package com.dukaandost.ticket;

import java.util.List;

/**
 * The model kept returning invalid ticket JSON until the retry cap was hit.
 * Not thrown for transport failures (Ollama down, timeout): those propagate unchanged (ADR-006).
 * <p>
 * The message names only the failing fields, never the customer's text or the model's reply (they may hold PII).
 */
public class TicketExtractionException extends RuntimeException {

    private final int attempts;
    private final List<String> failedFields;

    public TicketExtractionException(int attempts, List<String> failedFields) {
        super("Ticket extraction failed after " + attempts + " attempts; last invalid fields: " + failedFields);
        this.attempts = attempts;
        this.failedFields = List.copyOf(failedFields);
    }

    public int getAttempts() {
        return attempts;
    }

    public List<String> getFailedFields() {
        return failedFields;
    }
}
