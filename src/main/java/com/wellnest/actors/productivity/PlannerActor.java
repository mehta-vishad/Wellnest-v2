package com.wellnest.actors.productivity;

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
 * PlannerActor generates concise study plans with time segments and checkpoints
 * Uses distinct prompt template for structured planning
 */
public class PlannerActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "productivity-node";
    private final String actorType = "PlannerActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new PlannerActor(context, logger, llmActor));
    }

    private PlannerActor(ActorContext<WellNestMessage> context,
                        ActorRef<WellNestMessage> logger,
                        ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "PlannerActor initialized"));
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
            String.format("Generating study plan for user %s", message.userId)));
        
        String prompt = buildPlannerPrompt();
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
                "Study plan generated successfully"));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate study plan: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        pendingRequests.clear();
        return Behaviors.same();
    }

    private String buildPlannerPrompt() {
        return """
            You are a study planning expert. Create structured, time-based study plans that help students organize their learning effectively.
            
            Guidelines:
            - Generate plans with specific time segments (e.g., "Day 1: 2-3 hours", "Session 1: 45 minutes")
            - Include clear milestones and checkpoints
            - Suggest appropriate breaks between study blocks
            - End each day with a brief review session
            - Make plans realistic and achievable
            - Include specific activities, not just topics
            - Format with clear structure (bullets, numbers, or sections)
            - Keep total plan under 200 words
            
            Based on the user's request, create a detailed study plan with time blocks, milestones, and review checkpoints.
            """;
    }
}
