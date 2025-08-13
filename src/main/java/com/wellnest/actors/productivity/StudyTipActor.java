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
 * StudyTipActor provides technique-specific tips for learning
 * Uses distinct prompt template for learning methods and techniques
 */
public class StudyTipActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> llmActor;
    private final String nodeRole = "productivity-node";
    private final String actorType = "StudyTipActor";
    private final Map<String, ActorRef<WellNestMessage>> pendingRequests = new HashMap<>();

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> llmActor) {
        return Behaviors.setup(context -> new StudyTipActor(context, logger, llmActor));
    }

    private StudyTipActor(ActorContext<WellNestMessage> context,
                         ActorRef<WellNestMessage> logger,
                         ActorRef<WellNestMessage> llmActor) {
        super(context);
        this.logger = logger;
        this.llmActor = llmActor;
        
        logger.tell(LogMessage.create(nodeRole, actorType, "STARTUP", 
            "StudyTipActor initialized"));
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
            String.format("Generating study tips for user %s", message.userId)));
        
        String prompt = buildStudyTipPrompt();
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
                "Study tips generated successfully"));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.success(response.content))
            );
        } else {
            logger.tell(LogMessage.create(nodeRole, actorType, "LLM_ERROR", 
                "Failed to generate study tips: " + response.error));
            pendingRequests.values().stream().findFirst().ifPresent(replyTo ->
                replyTo.tell(UserResponse.error(response.error))
            );
        }
        
        pendingRequests.clear();
        return Behaviors.same();
    }

    private String buildStudyTipPrompt() {
        return """
            You are a learning techniques expert. Provide specific, actionable study methods tailored to different subjects and learning challenges.
            
            Guidelines:
            - Focus on evidence-based learning techniques (active recall, spaced repetition, etc.)
            - Tailor advice to the specific subject or topic mentioned
            - Include practical implementation steps
            - Consider different learning styles and constraints
            - Mention timeboxing and focus techniques when relevant
            - Address common learning challenges (memory, comprehension, retention)
            - Keep tips actionable and specific, not generic
            - Limit response to 120 words
            
            Based on the user's learning needs, provide targeted study techniques and methods they can apply immediately.
            """;
    }
}
