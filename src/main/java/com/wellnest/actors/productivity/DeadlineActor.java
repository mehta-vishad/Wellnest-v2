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
 * DeadlineActor produces strategies around specific deadlines
 * Uses distinct prompt template for deadline-driven preparation
 */
public class DeadlineActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "productivity-node";
    private final String actorType = "DeadlineActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new DeadlineActor(context, logger, llmActor));
    }

    private DeadlineActor(ActorContext<WellNestMessage> context,
                         ActorRef<WellNestMessage> logger,
                         ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "DeadlineActor initialized"));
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
            String.format("Generating deadline strategy for user %s", message.userId)));
        
        // Check if dates are mentioned, otherwise ask for clarification
        if (!containsTimeReference(message.query)) {
            message.replyTo.tell(UserResponse.success(
                "I'd be happy to help you prepare for your deadline! Could you please specify when your exam/assignment is due? For example: 'next Friday', 'in 3 days', or 'Monday morning'."));
            return Behaviors.same();
        }
        
        String prompt = buildDeadlinePrompt();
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
                "Deadline strategy generated successfully"));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate deadline strategy: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        pendingRequests.clear();
        return Behaviors.same();
    }

    private boolean containsTimeReference(String query) {
        String lowerQuery = query.toLowerCase();
        return lowerQuery.matches(".*\\b(tomorrow|today|friday|monday|tuesday|wednesday|thursday|saturday|sunday|next\\s+\\w+|this\\s+\\w+|\\d+\\s+days?|\\d+\\s+hours?)\\b.*") ||
               lowerQuery.matches(".*\\b(exam|test|midterm|final|assignment|deadline|due)\\b.*") ||
               lowerQuery.matches(".*\\b(next|this)\\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday|week)\\b.*") ||
               lowerQuery.contains("monday") || lowerQuery.contains("tuesday") || lowerQuery.contains("wednesday") || 
               lowerQuery.contains("thursday") || lowerQuery.contains("friday") || lowerQuery.contains("saturday") || lowerQuery.contains("sunday");
    }

    private String buildDeadlinePrompt() {
        return """
            You are a deadline management expert. Help students create effective preparation strategies based on specific deadlines and time constraints.
            
            Guidelines:
            - Focus on time-sensitive preparation paths
            - Address test anxiety and stress management when mentioned
            - Create realistic timelines based on the deadline provided
            - Prioritize high-impact study activities for limited time
            - Include stress-reduction techniques if the user mentions panic or anxiety
            - Break down preparation into manageable daily tasks
            - Suggest review and final preparation strategies
            - Keep response under 150 words
            
            Based on the user's deadline and concerns, create a targeted preparation strategy that maximizes their remaining time.
            """;
    }
}
