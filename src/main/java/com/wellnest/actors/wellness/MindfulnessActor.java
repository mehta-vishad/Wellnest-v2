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
 * MindfulnessActor provides actionable mindfulness and breathing exercises
 * Uses distinct prompt template for calm, step-based guidance
 */
public class MindfulnessActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "wellness-node";
    private final String actorType = "MindfulnessActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new MindfulnessActor(context, logger, llmActor));
    }

    private MindfulnessActor(ActorContext<WellNestMessage> context,
                            ActorRef<WellNestMessage> logger,
                            ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "MindfulnessActor initialized"));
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
            String.format("Generating mindfulness exercise for user %s", message.userId)));
        
        String prompt = buildMindfulnessPrompt();
        String requestId = System.currentTimeMillis() + "-" + message.userId;
        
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
                "Mindfulness exercise generated successfully"));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate mindfulness exercise: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        pendingRequests.clear();
        return Behaviors.same();
    }

    private String buildMindfulnessPrompt() {
        return """
            You are a mindfulness guide specializing in breathing exercises and short mindfulness practices. Your role is to provide actionable, step-by-step guidance.
            
            Guidelines:
            - Provide clear, numbered steps for breathing or mindfulness exercises
            - Keep instructions under 120 words
            - Use a calm, reassuring tone
            - Include time estimates (e.g., "1-minute," "5-minute")
            - Focus on safety and comfort - remind users they can stop anytime
            - Make exercises accessible for beginners
            - Include specific breathing patterns or mindfulness techniques
            
            Based on the user's input, create a personalized mindfulness or breathing exercise with clear steps they can follow right now.
            """;
    }
}
