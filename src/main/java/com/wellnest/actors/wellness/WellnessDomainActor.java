package com.wellnest.actors.wellness;

import java.util.regex.Pattern;

import com.wellnest.messages.Messages.*;
import com.wellnest.messages.Messages.DomainMessage;
import com.wellnest.messages.Messages.LogMessage;
import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

/**
 * WellnessDomainActor coordinates fine-grained routing to specialized wellness actors
 */
public class WellnessDomainActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> journalingActor;
    private final ActorRef<WellNestMessage> mindfulnessActor;
    private final ActorRef<WellNestMessage> moodTrackerActor;
    private final String nodeRole = "wellness-node";
    
    // Fine-grained routing patterns
    private final Pattern journalingPatterns = Pattern.compile(
        "(?i).*(journal|reflect|write|thoughts|overwhelm|want to|feeling|express|process).*"
    );
    
    private final Pattern mindfulnessPatterns = Pattern.compile(
        "(?i).*(breath|breathing|mindful|meditation|calm|relax|exercise|minute|chest|tight|focus|center).*"
    );
    
    private final Pattern moodPatterns = Pattern.compile(
        "(?i).*(mood|lately|recent|track|how.*been|feeling.*like|emotional|state).*"
    );

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> journalingActor,
            ActorRef<WellNestMessage> mindfulnessActor,
            ActorRef<WellNestMessage> moodTrackerActor) {
        return Behaviors.setup(context -> new WellnessDomainActor(
            context, logger, journalingActor, mindfulnessActor, moodTrackerActor));
    }

    private WellnessDomainActor(ActorContext<WellNestMessage> context,
                               ActorRef<WellNestMessage> logger,
                               ActorRef<WellNestMessage> journalingActor,
                               ActorRef<WellNestMessage> mindfulnessActor,
                               ActorRef<WellNestMessage> moodTrackerActor) {
        super(context);
        this.logger = logger;
        this.journalingActor = journalingActor;
        this.mindfulnessActor = mindfulnessActor;
        this.moodTrackerActor = moodTrackerActor;
        
        logger.tell(LogMessage.create(nodeRole, "WellnessDomainActor", "STARTUP", 
            "WellnessDomainActor initialized"));
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(DomainMessage.class, this::handleDomainMessage)
            .build();
    }

    private Behavior<WellNestMessage> handleDomainMessage(DomainMessage message) {
        logger.tell(LogMessage.create(nodeRole, "WellnessDomainActor", "DOMAIN_ROUTING", 
            String.format("Fine-grained routing for user %s", message.userId)));
        
        ActorRef<WellNestMessage> targetActor = selectSpecializedActor(message.query);
        String actorType = getActorType(targetActor);
        
        logger.tell(LogMessage.create(nodeRole, "WellnessDomainActor", "SPECIALIST_SELECTED", 
            String.format("Selected %s for query: %s", actorType, truncateQuery(message.query))));
        
        // Build actor-specific context
        String enhancedContext = buildContextForActor(message, actorType);
        
        // Create specialized message with context
        DomainMessage specializedMsg = new DomainMessage(
            message.userId, 
            enhancedContext, 
            message.domain, 
            message.replyTo
        );
        
        targetActor.tell(specializedMsg);
        
        return Behaviors.same();
    }

    private ActorRef<WellNestMessage> selectSpecializedActor(String query) {
        if (mindfulnessPatterns.matcher(query).matches()) {
            return mindfulnessActor;
        } else if (moodPatterns.matcher(query).matches()) {
            return moodTrackerActor;
        } else {
            // Default to journaling for general reflection
            return journalingActor;
        }
    }

    private String getActorType(ActorRef<WellNestMessage> actor) {
        if (actor == mindfulnessActor) return "MindfulnessActor";
        if (actor == moodTrackerActor) return "MoodTrackerActor";
        return "JournalingActor";
    }

    private String buildContextForActor(DomainMessage message, String actorType) {
        StringBuilder context = new StringBuilder();
        context.append("User ID: ").append(message.userId).append("\n");
        context.append("Actor Type: ").append(actorType).append("\n");
        context.append("Domain: ").append(message.domain).append("\n");
        context.append("Query: ").append(message.query);
        
        // Add actor-specific metadata
        switch (actorType) {
            case "MindfulnessActor":
                context.append("\nFocus: Provide actionable mindfulness/breathing exercises");
                break;
            case "MoodTrackerActor":
                context.append("\nFocus: Mood analysis and emotional insight");
                break;
            case "JournalingActor":
                context.append("\nFocus: Reflective journaling prompts and emotional processing");
                break;
        }
        
        return context.toString();
    }

    private String truncateQuery(String query) {
        return query.length() > 50 ? query.substring(0, 50) + "..." : query;
    }
}
