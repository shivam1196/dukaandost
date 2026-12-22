package com.dukaandost.chat;

/**
 * Assistant reply from {@code POST /api/chat}.
 * Not named ChatResponse to avoid clashing with Spring AI's org.springframework.ai.chat.model.ChatResponse.
 */
public record ChatReply(String reply) {
}
