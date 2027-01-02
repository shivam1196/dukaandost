package com.dukaandost.ticket;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/tickets}. Customer id and idempotency key come from headers, not from here.
 */
public record CreateTicketRequest(
        @NotBlank
        @Size(max = 2000)
        String message) {
}
