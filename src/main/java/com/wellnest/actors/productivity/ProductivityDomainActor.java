package com.wellnest.actors.productivity;

import java.util.regex.Pattern;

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
 * ProductivityDomainActor coordinates fine-grained routing to specialized productivity actors
 */
public class ProductivityDomainActor extends AbstractBehavior<WellNestMessage> {
    
    private final ActorRef<WellNestMessage> logger;
    private final ActorRef<WellNestMessage> plannerActor;
    private final ActorRef<WellNestMessage> deadlineActor;
    private final ActorRef<WellNestMessage> studyTipActor;
    private final String nodeRole = "productivity-node";
    
    // Fine-grained routing patterns
    private final Pattern plannerPatterns = Pattern.compile(
        "(?i).*(plan|schedule|organize|crash.*plan|\\d+.*day|study.*plan|time.*block).*"
    );
    
    private final Pattern studyTipPatterns = Pattern.compile(
        "(?i).*(study|tip|best.*way|how.*to|learn|technique|method|quick|effective|remember|recall|help.*me.*study|study.*for).*"
    );
    
    private final Pattern deadlinePatterns = Pattern.compile(
        "(?i).*(deadline|exam|midterm|final|due|tomorrow|friday|monday|tuesday|wednesday|thursday|saturday|sunday|next.*week).*"
    );

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> plannerActor,
            ActorRef<WellNestMessage> deadlineActor,
            ActorRef<WellNestMessage> studyTipActor) {
        return Behaviors.setup(context -> new ProductivityDomainActor(
            context, logger, plannerActor, deadlineActor, studyTipActor));
    }

    private ProductivityDomainActor(ActorContext<WellNestMessage> context,
                                   ActorRef<WellNestMessage> logger,
                                   ActorRef<WellNestMessage> plannerActor,
                                   ActorRef<WellNestMessage> deadlineActor,
                                   ActorRef<WellNestMessage> studyTipActor) {
        super(context);
        this.logger = logger;
        this.plannerActor = plannerActor;
        this.deadlineActor = deadlineActor;
        this.studyTipActor = studyTipActor;
        
        logger.tell(LogMessage.create(nodeRole, "ProductivityDomainActor", "STARTUP", 
            "ProductivityDomainActor initialized"));
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(DomainMessage.class, this::handleDomainMessage)
            .build();
    }

    private Behavior<WellNestMessage> handleDomainMessage(DomainMessage message) {
        logger.tell(LogMessage.create(nodeRole, "ProductivityDomainActor", "DOMAIN_ROUTING", 
            String.format("Fine-grained routing for user %s", message.userId)));
        
        ActorRef<WellNestMessage> targetActor = selectSpecializedActor(message.query);
        String actorType = getActorType(targetActor);
        
        logger.tell(LogMessage.create(nodeRole, "ProductivityDomainActor", "SPECIALIST_SELECTED", 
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
        // Check study tips first since "study" is most specific
        if (studyTipPatterns.matcher(query).matches()) {
            return studyTipActor;
        } else if (plannerPatterns.matcher(query).matches()) {
            return plannerActor;
        } else if (deadlinePatterns.matcher(query).matches()) {
            return deadlineActor;
        } else {
            // Default to study tips for general productivity questions
            return studyTipActor;
        }
    }

    private String getActorType(ActorRef<WellNestMessage> actor) {
        if (actor == plannerActor) return "PlannerActor";
        if (actor == deadlineActor) return "DeadlineActor";
        return "StudyTipActor";
    }

    private String buildContextForActor(DomainMessage message, String actorType) {
        StringBuilder context = new StringBuilder();
        context.append("User ID: ").append(message.userId).append("\n");
        context.append("Actor Type: ").append(actorType).append("\n");
        context.append("Domain: ").append(message.domain).append("\n");
        context.append("Query: ").append(message.query);
        
        // Add actor-specific metadata
        switch (actorType) {
            case "PlannerActor" -> context.append("\nFocus: Generate structured study plans with time segments");
            case "DeadlineActor" -> context.append("\nFocus: Deadline-driven preparation strategies");
            case "StudyTipActor" -> context.append("\nFocus: Learning techniques and study methods");
        }
        
        return context.toString();
    }

    private String truncateQuery(String query) {
        return query.length() > 50 ? query.substring(0, 50) + "..." : query;
    }
}
