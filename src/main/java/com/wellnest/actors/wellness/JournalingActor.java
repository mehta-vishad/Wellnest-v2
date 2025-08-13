package com.wellnest.actors.wellness;

import java.util.HashMap;
import java.util.Map;

import com.wellnest.messages.Messages.*;
import com.wellnest.messages.Messages.DomainMessage;
import com.wellnest.messages.Messages.LLMRequest;
import com.wellnest.messages.Messages.LLMResponse;
import com.wellnest.messages.Messages.LogMessage;
import com.wellnest.messages.Messages.UserResponse;
import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

/**
 * JournalingActor generates reflective journaling prompts
 * Uses distinct prompt template for emotional processing
 */
public class JournalingActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "wellness-node";
    private final String actorType = "JournalingActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new JournalingActor(context, logger, llmActor));
    }

    private JournalingActor(ActorContext<WellNestMessage> context,
                           ActorRef<WellNestMessage> logger,
                           ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "JournalingActor initialized"));
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(DomainMessage.class, this::handleDomainMessage)
            .onMessage(LLMResponse.class, this::handleLLMResponse)
            .build();
    }

    private Behavior<WellNestMessage> handleDomainMessage(DomainMessage message) {
        logger.tell(LogMessage.create(nodeRole, actorType, "REQUEST", 
            String.format("Generating journaling prompt for user %s", message.userId)));
        
        String prompt = buildJournalingPrompt();
        String requestId = System.currentTimeMillis() + "-" + message.userId;
        
        // Store the original replyTo for later use
        pendingRequests.put(requestId, message.replyTo);
        
        LLMRequest llmRequest = new LLMRequest(
            prompt,
            message.query,
            actorType + ":" + requestId,
            getContext().getSelf()
        );
        
        llmActor.tell(llmRequest);
        
        return Behaviors.same();
    }

    private Behavior<WellNestMessage> handleLLMResponse(LLMResponse response) {
        if (response.success) {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_SUCCESS", 
                "Journaling prompt generated successfully"));
            // For simplicity, we'll send the response to the most recent request
            // In a real system, you'd track request IDs properly
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate journaling prompt: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        // Clear pending requests (simplified)
        pendingRequests.clear();
        
        return Behaviors.same();
    }

    private String buildJournalingPrompt() {
        return """
            You are a compassionate journaling guide. Your role is to create reflective journaling prompts that help users process their emotions and thoughts.
            
            Guidelines:
            - Generate 2-4 thoughtful sentences that encourage reflection
            - Use a warm, supportive tone
            - Focus on emotional processing and self-discovery
            - Include one actionable journaling seed or follow-up question
            - Avoid giving direct advice; instead, guide the user to explore their own insights
            - Keep responses under 100 words
            
            Based on the user's input, create a personalized journaling prompt that helps them explore their feelings and thoughts in a safe, reflective way.
            """;
    }
}
