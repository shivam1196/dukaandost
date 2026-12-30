package com.dukaandost.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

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
     * Streams the reply as Server-Sent Events. Event names:
     * <ul>
     *   <li>{@code token}: one piece of the reply, to append as-is (may start with a space)</li>
     *   <li>{@code done}: reply finished; the client must close its EventSource, otherwise the
     *       browser reconnects and the same question goes to the model again</li>
     *   <li>{@code error}: generation failed; data holds a message safe to show the customer</li>
     * </ul>
     * Errors arrive as an event rather than an HTTP status because the 200 response has
     * usually been committed before the model fails.
     */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatChunk>> stream(@RequestParam @NotBlank @Size(max = 2000) String message) {
        long start = System.nanoTime();
        AtomicInteger chunks = new AtomicInteger();

        // defer: anything thrown while building the model call also becomes an error signal below.
        Flux<ServerSentEvent<ChatChunk>> tokens = Flux.defer(() -> chatService.stream(message))
                .filter(text -> !text.isEmpty()) // Ollama's final chunk usually carries no text
                .doOnNext(text -> {
                    if (chunks.incrementAndGet() == 1) {
                        log.info("chat stream first token after {} ms", elapsedMs(start));
                    }
                })
                .map(text -> event("token", text));

        // Never log the message or reply text (personal data), only timings and counts.
        return tokens
                .concatWith(Mono.fromSupplier(() -> event("done", "")))
                .onErrorResume(e -> {
                    log.warn("chat stream failed after {} ms, {} chunks: {}: {}",
                            elapsedMs(start), chunks.get(), e.getClass().getSimpleName(), e.getMessage());
                    return Mono.just(event("error",
                            "Assistant is temporarily unavailable. Please try again in a moment."));
                })
                // Cancel = client went away (tab closed, Stop). Cancelling also closes the Ollama
                // connection, which stops generation there.
                .doOnCancel(() -> log.info("chat stream cancelled by client after {} ms, {} chunks",
                        elapsedMs(start), chunks.get()))
                .doFinally(signal -> log.info("chat stream ended ({}) in {} ms, {} chunks",
                        signal, elapsedMs(start), chunks.get()));
    }

    private static ServerSentEvent<ChatChunk> event(String name, String text) {
        return ServerSentEvent.builder(new ChatChunk(text)).event(name).build();
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
