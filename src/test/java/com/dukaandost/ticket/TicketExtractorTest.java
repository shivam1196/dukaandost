package com.dukaandost.ticket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit test with a mocked {@link ChatModel}: no Spring context, no Ollama. The real ChatClient and
 * BeanOutputConverter run, so the tests show what entity() sends to the model and what it does with the reply.
 */
class TicketExtractorTest {

    private ChatModel chatModel;
    private TicketExtractor extractor;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        // ChatClient starts every request from the model's options; a plain mock would return null.
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        extractor = new TicketExtractor(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/ticket-extraction.st"));
    }

    private void modelReplies(String text) {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(text)))));
    }

    private Prompt sentPrompt() {
        var captor = ArgumentCaptor.forClass(Prompt.class);
        org.mockito.Mockito.verify(chatModel).call(captor.capture());
        return captor.getValue();
    }

    @Test
    void parsesModelJsonIntoDraft() {
        modelReplies("""
                {"orderId": 1, "issueType": "DAMAGED", "summary": "Item arrived broken", "sentiment": "NEGATIVE"}""");

        var draft = extractor.extract("Order 1 ka saaman toota aaya");

        assertThat(draft).isEqualTo(new TicketDraft(1L, IssueType.DAMAGED, "Item arrived broken", Sentiment.NEGATIVE));
    }

    @Test
    void keepsNullOrderId() {
        modelReplies("""
                {"orderId": null, "issueType": "DAMAGED", "summary": "Item arrived damaged", "sentiment": "NEGATIVE"}""");

        assertThat(extractor.extract("Mera saaman kharab aaya").orderId()).isNull();
    }

    @Test
    void stripsMarkdownCodeFenceFromReply() {
        // Small models often wrap JSON in ```json fences despite the instructions; the converter cleans that.
        modelReplies("""
                ```json
                {"orderId": 3, "issueType": "WRONG_ITEM", "summary": "Wrong size", "sentiment": "NEUTRAL"}
                ```""");

        assertThat(extractor.extract("order 3 me galat size aaya").issueType()).isEqualTo(IssueType.WRONG_ITEM);
    }

    @Test
    void sendsExtractionPromptFormatInstructionsAndTemperatureZero() {
        modelReplies("""
                {"orderId": null, "issueType": "OTHER", "summary": "Question", "sentiment": "NEUTRAL"}""");

        extractor.extract("Gift wrap milta hai?");

        var prompt = sentPrompt();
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
        modelReplies("""
                {"orderId": null, "issueType": "OTHER", "summary": "Odd message", "sentiment": "NEUTRAL"}""");

        extractor.extract("mera {order} kahan hai {{test}}");

        assertThat(sentPrompt().getUserMessage().getText()).startsWith("mera {order} kahan hai {{test}}");
    }

    // ---- Known gaps that step 3 (validation-retry) must handle ----

    @Test
    void unknownEnumValueFailsWhileParsing() {
        modelReplies("""
                {"orderId": 1, "issueType": "BROKEN", "summary": "Broken", "sentiment": "NEGATIVE"}""");

        assertThatThrownBy(() -> extractor.extract("order 1 toota"))
                .isInstanceOf(tools.jackson.core.JacksonException.class);
    }

    @Test
    void entityDoesNotRunBeanValidation() {
        // summary is @NotBlank and sentiment is @NotNull, yet entity() returns the draft without complaint.
        modelReplies("""
                {"orderId": 1, "issueType": "DAMAGED", "summary": "", "sentiment": null}""");

        var draft = extractor.extract("order 1 toota");

        assertThat(draft.summary()).isEmpty();
        assertThat(draft.sentiment()).isNull();
    }
}
