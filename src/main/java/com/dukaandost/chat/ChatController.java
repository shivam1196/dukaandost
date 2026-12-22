package com.dukaandost.chat;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatReply chat(@Valid @RequestBody ChatRequest request) {
        long start = System.nanoTime();
        String reply = chatService.chat(request.message());
        if (reply == null) {
            reply = ""; // model returned no text
        }
        // Never log the customer's message or the reply text: they may contain personal data.
        log.info("chat completed in {} ms, reply length {} chars",
                (System.nanoTime() - start) / 1_000_000, reply.length());
        return new ChatReply(reply);
    }

    /**
     * The LLM server (Ollama) could not be reached.
     */
    @ExceptionHandler(ResourceAccessException.class)
    public ProblemDetail llmUnavailable(ResourceAccessException e) {
        log.warn("LLM unavailable: {}", e.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Assistant is temporarily unavailable. Please try again in a moment.");
        problem.setTitle("Assistant unavailable");
        return problem;
    }
}
