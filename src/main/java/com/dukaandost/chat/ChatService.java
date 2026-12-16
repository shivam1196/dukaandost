package com.dukaandost.chat;


import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class ChatService {


    private final ChatClient chatClient;;


    public ChatService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }


    public String chat(String userMessage) {
        return chatClient.prompt().user(userMessage).call().content();
    }
}
