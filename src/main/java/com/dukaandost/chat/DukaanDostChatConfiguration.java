package com.dukaandost.chat;

import com.dukaandost.store.StoreProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class DukaanDostChatConfiguration {

    @Bean
    public ChatClient createChatClient(ChatClient.Builder chatClientBuilder,
                                       @Value("classpath:prompts/support-system.st") Resource systemPrompt,
                                       StoreProperties storeProperties) {
        // The prompt is a StringTemplate: {storeName} and {tone} are filled in from config on every request.
        // A missing value fails the request instead of sending a half-filled prompt to the model.
        return chatClientBuilder
                .defaultSystem(system -> system
                        .text(systemPrompt)
                        .param("storeName", storeProperties.name())
                        .param("tone", storeProperties.tone()))
                .build();
    }
}
