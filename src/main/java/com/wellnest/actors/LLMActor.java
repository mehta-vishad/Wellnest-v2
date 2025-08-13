package com.wellnest.actors;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wellnest.messages.Messages.LLMRequest;
import com.wellnest.messages.Messages.LLMResponse;
import com.wellnest.messages.Messages.LogMessage;
import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * LLMActor handles live OpenAI API calls with proper error handling
 * No mock mode - only live LLM inference
 */
public class LLMActor extends AbstractBehavior<WellNestMessage> {
    
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final ActorRef<WellNestMessage> logger;
    private final String nodeRole;
    private final String apiKey;

    public static Behavior<WellNestMessage> create(ActorRef<WellNestMessage> logger, String nodeRole) {
        return Behaviors.setup(context -> new LLMActor(context, logger, nodeRole));
    }

    private LLMActor(ActorContext<WellNestMessage> context, ActorRef<WellNestMessage> logger, String nodeRole) {
        super(context);
        this.logger = logger;
        this.nodeRole = nodeRole;
        this.objectMapper = new ObjectMapper();
        this.httpClient = new OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(30))
            .readTimeout(Duration.ofSeconds(60))
            .build();
        
        // Get API key from system property (set from .env or environment)
        String tempApiKey = System.getProperty("OPENAI_API_KEY");
        if (tempApiKey == null) {
            tempApiKey = System.getenv("OPENAI_API_KEY");
        }
        if (tempApiKey == null || tempApiKey.trim().isEmpty()) {
            getContext().getLog().error("OPENAI_API_KEY not available");
            throw new IllegalStateException("OPENAI_API_KEY not available");
        }
        this.apiKey = tempApiKey;
        
        logger.tell(LogMessage.create(nodeRole, "LLMActor", "STARTUP", "LLMActor initialized"));
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(LLMRequest.class, this::handleLLMRequest)
            .build();
    }

    private Behavior<WellNestMessage> handleLLMRequest(LLMRequest request) {
        logger.tell(LogMessage.create(nodeRole, "LLMActor", "LLM_REQUEST", 
            String.format("Processing request for %s", request.actorType)));

        // Execute async OpenAI call
        CompletableFuture<LLMResponse> future = callOpenAI(request.prompt, request.userContext, request.actorType);
        
        getContext().pipeToSelf(future, (response, throwable) -> {
            if (throwable != null) {
                logger.tell(LogMessage.create(nodeRole, "LLMActor", "LLM_ERROR", 
                    "OpenAI call failed: " + throwable.getMessage()));
                LLMResponse errorResponse = LLMResponse.error(throwable.getMessage());
                request.replyTo.tell(errorResponse);
                return errorResponse;
            }
            
            logger.tell(LogMessage.create(nodeRole, "LLMActor", "LLM_SUCCESS", 
                String.format("OpenAI response received for %s", request.actorType)));
            request.replyTo.tell(response);
            return response;
        });

        return Behaviors.same();
    }

    private CompletableFuture<LLMResponse> callOpenAI(String prompt, String userContext, String actorType) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Build the complete prompt
                String fullPrompt = buildFullPrompt(prompt, userContext, actorType);
                
                // Create OpenAI request body
                String requestBody = buildOpenAIRequest(fullPrompt);
                
                // Make HTTP request
                Request request = new Request.Builder()
                    .url("https://api.openai.com/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(requestBody, MediaType.get("application/json")))
                    .build();

                try (Response response = httpClient.newCall(request).execute()) {
                    if (!response.isSuccessful()) {
                        String errorMsg = "HTTP " + response.code();
                        if (response.body() != null) {
                            try {
                                String errorBody = response.body().string();
                                JsonNode errorJson = objectMapper.readTree(errorBody);
                                if (errorJson.has("error") && errorJson.get("error").has("message")) {
                                    errorMsg = errorJson.get("error").get("message").asText();
                                }
                            } catch (IOException e) {
                                // Use basic error message if parsing fails
                            }
                        }
                        return LLMResponse.error(errorMsg);
                    }

                    if (response.body() == null) {
                        return LLMResponse.error("Empty response from OpenAI");
                    }

                    String responseBody = response.body().string();
                    JsonNode jsonResponse = objectMapper.readTree(responseBody);
                    
                    if (jsonResponse.has("choices") && jsonResponse.get("choices").size() > 0) {
                        JsonNode choice = jsonResponse.get("choices").get(0);
                        if (choice.has("message") && choice.get("message").has("content")) {
                            String content = choice.get("message").get("content").asText();
                            return LLMResponse.success(content);
                        }
                    }
                    
                    return LLMResponse.error("Invalid response format from OpenAI");
                }
                
            } catch (IOException e) {
                return LLMResponse.error("Network error: " + e.getMessage());
            } catch (Exception e) {
                return LLMResponse.error("Request failed: " + e.getMessage());
            }
        });
    }

    private String buildFullPrompt(String systemPrompt, String userContext, String actorType) {
        StringBuilder fullPrompt = new StringBuilder();
        fullPrompt.append("Actor Type: ").append(actorType).append("\n\n");
        fullPrompt.append("System Instructions: ").append(systemPrompt).append("\n\n");
        fullPrompt.append("User Context: ").append(userContext);
        return fullPrompt.toString();
    }

    private String buildOpenAIRequest(String prompt) throws JsonProcessingException {
        return objectMapper.writeValueAsString(new OpenAIRequest(prompt));
    }

    // OpenAI API request structure
    private static class OpenAIRequest {
        @SuppressWarnings("unused")
        public final String model = "gpt-4-1106-preview"; // Using closest available model to gpt-4.1-nano
        @SuppressWarnings("unused")
        public final Message[] messages;
        @SuppressWarnings("unused")
        public final int max_tokens = 500;
        @SuppressWarnings("unused")
        public final double temperature = 0.7;

        public OpenAIRequest(String content) {
            this.messages = new Message[]{new Message("user", content)};
        }

        public static class Message {
            @SuppressWarnings("unused")
            public final String role;
            @SuppressWarnings("unused")
            public final String content;

            public Message(String role, String content) {
                this.role = role;
                this.content = content;
            }
        }
    }
}
