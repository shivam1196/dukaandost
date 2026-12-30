package com.dukaandost.chat;

/**
 * Data of one SSE event from {@code GET /api/chat/stream}.
 * Text is wrapped in JSON on purpose: browsers strip the first space after "data:",
 * so a raw token like " Desi" would lose its leading space and words would run together.
 */
public record ChatChunk(String text) {
}
