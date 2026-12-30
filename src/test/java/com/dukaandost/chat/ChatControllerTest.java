package com.dukaandost.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dukaandost.store.StoreProperties;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

/**
 * Web layer test for the chat endpoints with a mocked {@link ChatModel}: no Ollama, no database, no Docker.
 * <p>
 * Everything between the controller and the model is real: {@link ChatService}, the {@code ChatClient}
 * bean from {@link DukaanDostChatConfiguration} (system prompt template + store config), and
 * {@link com.dukaandost.web.ApiExceptionHandler}. Only the model at the very end is fake, so the tests
 * check the whole flow from HTTP request to the {@link Prompt} the model receives.
 */
@WebMvcTest(controllers = ChatController.class, properties = {
        "spring.docker.compose.enabled=false",
        "dukaandost.store.name=Test Store",
        "dukaandost.store.tone=friendly"
})
@Import({ChatService.class, DukaanDostChatConfiguration.class})
@ImportAutoConfiguration(ChatClientAutoConfiguration.class) // provides ChatClient.Builder
@EnableConfigurationProperties(StoreProperties.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ChatController chatController;

    @MockitoBean
    private ChatModel chatModel;

    @BeforeEach
    void stubModelOptions() {
        // ChatClient starts every request from the model's options (getOptions().mutate()).
        // A plain mock returns null there, so give it empty options like a real model would.
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
    }

    // ---- POST /api/chat ----

    @Test
    void chatReturnsModelReplyAndSendsSystemPromptWithStoreName() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenReturn(reply("Namaste! Main Test Store ka assistant hu."));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Hi, aap kaun ho?"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Namaste! Main Test Store ka assistant hu."));

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(prompt.capture());
        // Store name comes from config into the system prompt template.
        assertThat(prompt.getValue().getSystemMessage().getText())
                .contains("Test Store")
                .doesNotContain("{storeName}");
        assertThat(prompt.getValue().getUserMessage().getText()).isEqualTo("Hi, aap kaun ho?");
    }

    @Test
    void chatRejectsBlankMessageWithoutCallingModel() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"  "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void chatReturns503WhenModelFailsTemporarily() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenThrow(new TransientAiException("model overloaded"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Hi"}"""))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Assistant unavailable"));
    }

    @Test
    void chatReturns502WhenModelRejectsRequest() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenThrow(new NonTransientAiException("model not found"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Hi"}"""))
                .andExpect(status().isBadGateway());
    }

    @Test
    void chatReturns500WithoutLeakingExceptionMessage() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("secret internal detail"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Hi"}"""))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("secret internal detail"))));
    }

    // ---- GET /api/chat/stream ----

    @Test
    void streamSendsTokensThenDone() throws Exception {
        when(chatModel.stream(any(Prompt.class)))
                .thenReturn(Flux.just(reply("Namaste"), reply(""), reply(" Desi"), reply("")));

        String body = streamBody("/api/chat/stream?message=Hi");

        // Spring writes "data: " (with a space); the token's own leading space is kept. Empty chunks are dropped.
        assertThat(body).isEqualTo("""
                event:token
                data: {"text":"Namaste"}

                event:token
                data: {"text":" Desi"}

                event:done
                data: {"text":""}

                """);
    }

    @Test
    void streamSendsErrorEventWhenModelFails() throws Exception {
        when(chatModel.stream(any(Prompt.class)))
                .thenReturn(Flux.concat(Flux.just(reply("Nam")), Flux.error(new RuntimeException("connection refused"))));

        String body = streamBody("/api/chat/stream?message=Hi");

        assertThat(body)
                .contains("event:token\ndata: {\"text\":\"Nam\"}")
                .contains("event:error\ndata: {\"text\":\"Assistant is temporarily unavailable.")
                .doesNotContain("connection refused")
                .doesNotContain("event:done");
    }

    @Test
    void streamRejectsBlankMessage() throws Exception {
        mockMvc.perform(get("/api/chat/stream").param("message", ""))
                .andExpect(status().isBadRequest());

        verify(chatModel, never()).stream(any(Prompt.class));
    }

    /**
     * Client disconnect (tab closed, Stop) shows up as a cancel on the returned Flux.
     * It must travel all the way up to the model call, otherwise the model keeps generating for nobody.
     */
    @Test
    void cancellingTheStreamCancelsTheModelCall() {
        AtomicBoolean modelCancelled = new AtomicBoolean();
        when(chatModel.stream(any(Prompt.class)))
                .thenReturn(Flux.<ChatResponse>never().doOnCancel(() -> modelCancelled.set(true)));

        Disposable subscription = chatController.stream("Hi").subscribe();
        subscription.dispose(); // what Spring MVC does when the client goes away

        assertThat(modelCancelled).isTrue();
    }

    private String streamBody(String url) throws Exception {
        MvcResult started = mockMvc.perform(get(url))
                .andExpect(request().asyncStarted())
                .andReturn();
        return mockMvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static ChatResponse reply(String text) {
        return new ChatResponse(java.util.List.of(new Generation(new AssistantMessage(text))));
    }
}
