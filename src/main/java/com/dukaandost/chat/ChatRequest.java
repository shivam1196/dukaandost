package com.dukaandost.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Customer message sent to {@code POST /api/chat}.
 * The size cap keeps a single request from sending a huge prompt to the model.
 */
public record ChatRequest(
        @NotBlank
        @Size(max = 2000)
        String message) {
}
