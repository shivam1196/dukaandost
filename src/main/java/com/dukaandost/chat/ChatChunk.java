package com.dukaandost.chat;

/**
 * Data of one SSE event from {@code GET /api/chat/stream}, sent as JSON.
 * <p>
 * Tokens often start with a space (" Desi"), and browsers strip one space after "data:".
 * Spring MVC writes "data: " with its own space, so a raw token would survive too, but JSON keeps
 * the text exact no matter how the SSE line is written, and leaves room for more fields later.
 */
public record ChatChunk(String text) {
}
