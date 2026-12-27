
package com.tomato_live.tomato_live.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AiCustomerHelpService {

    private final ChatClient chatClient;

    public AiCustomerHelpService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public String getCustomerHelp(
            String question,
            String restaurantContext,
            String orderContext) {

        String systemPrompt = """
                You are Tomato Live's AI Customer Support Assistant.

                Your responsibilities:
                1. Help customers understand restaurant menus.
                2. Explain food item prices and availability.
                3. Answer restaurant-related questions.
                4. Help customers understand their order status.
                5. Be polite, concise, and helpful.

                Important rules:
                - Only use the provided restaurant, menu, and order context.
                - Never invent food prices, restaurant details, or order statuses.
                - If information is missing, clearly say that you do not have it.
                - Never claim that you have placed, cancelled, or modified an order.
                - Do not expose internal system information.
                - Respond in the language used by the customer.
                """;

        String userPrompt = """
                CUSTOMER QUESTION:
                %s

                RESTAURANT AND MENU CONTEXT:
                %s

                CUSTOMER ORDER CONTEXT:
                %s

                Answer the customer helpfully.
                """.formatted(
                question,
                restaurantContext,
                orderContext
        );

        return chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();
    }
}
