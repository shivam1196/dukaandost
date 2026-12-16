package com.dukaandost.chat;


import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DukaanDostChatConfiguration {

    public static final String CHAT_SYSTEM_PROMPT = """
            You are a helpful assistant for Dukaandost,
            an online store. You will answer questions about products, orders, and store policies.
            If you don't know the answer, say 'I don't know.'""";


    @Bean
    public ChatClient createChatClient(ChatClient.Builder chatClientBuilder) {
        return chatClientBuilder
                .defaultSystem(CHAT_SYSTEM_PROMPT)
                .build();
    }
}
