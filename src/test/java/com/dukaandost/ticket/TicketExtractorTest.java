package com.dukaandost.ticket;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.core.io.ClassPathResource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test with a mocked {@link ChatModel}: no Spring context, no Ollama. The real ChatClient, BeanOutputConverter
 * and Bean Validation run, so the tests show what is sent to the model, how each reply is handled, and when
 * the extractor retries. The replies are written by the tests: this checks our code, not the model's quality.
 */
class TicketExtractorTest {

    private static final String VALID = """
            {"orderId": 1, "issueType": "DAMAGED", "summary": "Item arrived broken", "sentiment": "NEGATIVE"}""";

    private ChatModel chatModel;
    private TicketExtractor extractor;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        // ChatClient starts every request from the model's options; a plain mock would return null.
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        extractor = new TicketExtractor(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/ticket-extraction.st"),
                Validation.buildDefaultValidatorFactory().getValidator());
    }

    /** The model answers with these texts in order; the last one repeats if there are more calls. */
    private void modelReplies(String first, String... rest) {
        var responses = Arrays.stream(rest).map(TicketExtractorTest::response).toArray(ChatResponse[]::new);
        when(chatModel.call(any(Prompt.class))).thenReturn(response(first), responses);
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private List<Prompt> sentPrompts(int expectedCalls) {
        var captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(expectedCalls)).call(captor.capture());
        return captor.getAllValues();
    }

    private static String textOf(Message message) {
        return message.getText();
    }

    // ---- Happy path: one call ----

    @Test
    void parsesModelJsonIntoDraft() {
        modelReplies(VALID);

        var draft = extractor.extract("Order 1 ka saaman toota aaya");

        assertThat(draft).isEqualTo(new TicketDraft(1L, IssueType.DAMAGED, "Item arrived broken", Sentiment.NEGATIVE));
        sentPrompts(1);
    }

    @Test
    void nullOrderIdIsValidAndNotRetried() {
        modelReplies("""
                {"orderId": null, "issueType": "DAMAGED", "summary": "Item arrived damaged", "sentiment": "NEGATIVE"}""");

        assertThat(extractor.extract("Mera saaman kharab aaya").orderId()).isNull();
        sentPrompts(1);
    }

    @Test
    void stripsMarkdownCodeFenceFromReply() {
        // Small models often wrap JSON in ```json fences despite the instructions; the converter cleans that.
        modelReplies("""
                ```json
                {"orderId": 3, "issueType": "WRONG_ITEM", "summary": "Wrong size", "sentiment": "NEUTRAL"}
                ```""");

        assertThat(extractor.extract("order 3 me galat size aaya").issueType()).isEqualTo(IssueType.WRONG_ITEM);
        sentPrompts(1);
    }

    @Test
    void sendsExtractionPromptFormatInstructionsAndTemperatureZero() {
        modelReplies(VALID);

        extractor.extract("Gift wrap milta hai?");

        var prompt = sentPrompts(1).getFirst();
        var system = prompt.getInstructions().stream()
                .filter(m -> m.getMessageType() == MessageType.SYSTEM).findFirst().orElseThrow().getText();
        var user = prompt.getUserMessage().getText();

        assertThat(system).contains("support ticket").doesNotContain("DukaanDost");
        assertThat(user).startsWith("Gift wrap milta hai?").contains("JSON Schema").contains("NOT_DELIVERED");
        assertThat(prompt.getOptions().getTemperature()).isEqualTo(0.0);
    }

    @Test
    void customerMessageWithBracesIsSentAsIs() {
        // The message must not be treated as a template: braces in customer text must not break the request.
        modelReplies(VALID);

        extractor.extract("mera {order} kahan hai {{test}}");

        assertThat(sentPrompts(1).getFirst().getUserMessage().getText()).startsWith("mera {order} kahan hai {{test}}");
    }

    // ---- Validation-retry ----

    @Test
    void unknownEnumIsRetriedWithPreviousReplyAndError() {
        var broken = """
                {"orderId": 1, "issueType": "BROKEN", "summary": "Broken", "sentiment": "NEGATIVE"}""";
        modelReplies(broken, VALID);

        var draft = extractor.extract("order 1 toota");

        assertThat(draft.issueType()).isEqualTo(IssueType.DAMAGED);
        var retry = sentPrompts(2).get(1).getInstructions();
        // system, original user message, the model's bad reply, then our feedback
        assertThat(retry).extracting(Message::getMessageType).containsExactly(
                MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.USER);
        assertThat(textOf(retry.get(1))).startsWith("order 1 toota");
        assertThat(textOf(retry.get(2))).isEqualTo(broken);
        assertThat(textOf(retry.get(3))).contains("not valid").contains("BROKEN");
    }

    @Test
    void beanValidationFailureIsRetriedWithFieldErrors() {
        modelReplies("""
                {"orderId": 1, "issueType": "DAMAGED", "summary": "", "sentiment": null}""", VALID);

        var draft = extractor.extract("order 1 toota");

        assertThat(draft.summary()).isEqualTo("Item arrived broken");
        var feedback = textOf(sentPrompts(2).get(1).getInstructions().getLast());
        assertThat(feedback).contains("summary:").contains("sentiment:");
    }

    @Test
    void summaryLongerThan200CharsIsRetried() {
        var tooLong = "x".repeat(201);
        modelReplies("""
                {"orderId": 1, "issueType": "DAMAGED", "summary": "%s", "sentiment": "NEGATIVE"}""".formatted(tooLong),
                VALID);

        extractor.extract("order 1 toota");

        assertThat(textOf(sentPrompts(2).get(1).getInstructions().getLast())).contains("summary:");
    }

    @Test
    void nonJsonAndEmptyRepliesAreRetried() {
        modelReplies("Namaste! Aapka ticket ban gaya hai.", "", VALID);

        assertThat(extractor.extract("order 1 toota")).isNotNull();
        sentPrompts(3);
    }

    @Test
    void givesUpAfterThreeInvalidReplies() {
        modelReplies("""
                {"orderId": 1, "issueType": "DAMAGED", "summary": "", "sentiment": "NEGATIVE"}""");

        var thrown = catchThrowable(() -> extractor.extract("order 1 toota"));

        assertThat(thrown).isInstanceOf(TicketExtractionException.class);
        var e = (TicketExtractionException) thrown;
        assertThat(e.getAttempts()).isEqualTo(3);
        assertThat(e.getFailedFields()).containsExactly("summary");
        // The exception message must not carry the customer's text.
        assertThat(e.getMessage()).doesNotContain("toota");
        sentPrompts(3);
    }

    @Test
    void transportFailureIsNotRetriedHere() {
        // Ollama down / timeout: Spring AI's own retry (ADR-006) handles it, this loop must not add more calls.
        when(chatModel.call(any(Prompt.class))).thenThrow(new TransientAiException("connection refused"));

        var thrown = catchThrowable(() -> extractor.extract("order 1 toota"));

        assertThat(thrown).isInstanceOf(TransientAiException.class);
        sentPrompts(1);
    }
}
