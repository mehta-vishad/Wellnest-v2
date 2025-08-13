package com.wellnest.actors.wellness;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
 * MoodTrackerActor infers and tracks mood from user text
 * Maintains in-memory mood state and provides LLM-generated summaries
 */
public class MoodTrackerActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "wellness-node";
    private final String actorType = "MoodTrackerActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();
    
    // In-memory mood tracking
    private final Map<String, List<String>> userMoodHistory = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new MoodTrackerActor(context, logger, llmActor));
    }

    private MoodTrackerActor(ActorContext<WellNestMessage> context,
                            ActorRef<WellNestMessage> logger,
                            ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "MoodTrackerActor initialized"));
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
            String.format("Processing mood-related query for user %s", message.userId)));
        
        // Track this interaction
        userMoodHistory.computeIfAbsent(message.userId, k -> new ArrayList<>())
                      .add(System.currentTimeMillis() + ": " + message.query);
        
        // Keep only last 10 entries per user
        List<String> history = userMoodHistory.get(message.userId);
        if (history.size() > 10) {
            history.subList(0, history.size() - 10).clear();
        }
        
        boolean isQueryAboutMood = isQueryAboutRecentMood(message.query);
        String prompt = isQueryAboutMood ? buildMoodSummaryPrompt() : buildMoodReflectionPrompt();
        String context = isQueryAboutMood ? buildMoodContext(message.userId, message.query) : message.query;
        
        String requestId = System.currentTimeMillis() + "-" + message.userId;
        pendingRequests.put(requestId, message.replyTo);
        
        LLMRequest llmRequest = new LLMRequest(
            prompt,
            context,
            actorType + ":" + requestId,
            getContext().getSelf()
        );
        
        llmActor.tell(llmRequest);
        
        return Behaviors.same();
    }

    private Behavior<WellNestMessage> handleLLMResponse(LLMResponse response) {
        if (response.success) {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_SUCCESS", 
                "Mood analysis generated successfully"));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate mood analysis: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        pendingRequests.clear();
        return Behaviors.same();
    }

    private boolean isQueryAboutRecentMood(String query) {
        return query.toLowerCase().contains("mood") && 
               (query.toLowerCase().contains("lately") || 
                query.toLowerCase().contains("recent") || 
                query.toLowerCase().contains("been"));
    }

    private String buildMoodContext(String userId, String query) {
        List<String> history = userMoodHistory.get(userId);
        StringBuilder context = new StringBuilder();
        context.append("User Query: ").append(query).append("\n\n");
        context.append("Recent Mood History:\n");
        
        if (history != null && !history.isEmpty()) {
            history.stream().limit(5).forEach(entry -> 
                context.append("- ").append(entry).append("\n"));
        } else {
            context.append("- No previous mood data available\n");
        }
        
        return context.toString();
    }

    private String buildMoodSummaryPrompt() {
        return """
            You are a compassionate mood analyst. Analyze the user's recent mood patterns and provide a reflective summary.
            
            Guidelines:
            - Provide a concise, empathetic reflection (2-3 sentences)
            - Look for emotional patterns in their recent interactions
            - Use supportive, non-diagnostic language
            - Focus on insights that might help the user understand their emotional journey
            - Avoid clinical terminology or medical advice
            - Be gentle and validating
            
            Based on their query and mood history, provide a thoughtful reflection on their recent emotional patterns.
            """;
    }

    private String buildMoodReflectionPrompt() {
        return """
            You are a mood-aware companion. Provide a brief, emotionally attuned micro-reflection based on the user's current expression.
            
            Guidelines:
            - Generate 1-2 sentences that reflect understanding of their emotional state
            - Use validating, supportive language
            - Help them feel heard and understood
            - Avoid giving advice; focus on emotional acknowledgment
            - Keep response under 50 words
            
            Based on their current message, provide a brief emotional reflection that shows you understand their feelings.
            """;
    }
}
