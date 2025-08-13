package com.wellnest.actors;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;
import akka.actor.typed.receptionist.Receptionist;
import akka.actor.typed.receptionist.ServiceKey;
import com.wellnest.ai.IntentDetector;
import com.wellnest.messages.WellNestMessage;
import com.wellnest.messages.Messages.UserQuery;
import com.wellnest.messages.Messages.DomainMessage;
import com.wellnest.messages.Messages.LogMessage;
import com.wellnest.messages.Messages.UserResponse;

/**
 * RouterActor performs coarse intent detection and cross-cluster routing
 */
public class RouterActor extends AbstractBehavior<WellNestMessage> {
    
    // Internal message for handling Receptionist listings
    public static class RouterListing implements WellNestMessage {
        public final Receptionist.Listing listing;
        public RouterListing(Receptionist.Listing listing) {
            this.listing = listing;
        }
    }
    
    // Service keys for cross-cluster discovery
    public static final ServiceKey<WellNestMessage> WELLNESS_ROUTER_KEY = 
        ServiceKey.create(WellNestMessage.class, "wellness-router");
    public static final ServiceKey<WellNestMessage> PRODUCTIVITY_ROUTER_KEY = 
        ServiceKey.create(WellNestMessage.class, "productivity-router");
    
    private final ActorRef<WellNestMessage> logger;
    private final String nodeRole;
    private final IntentDetector intentDetector;
    private ActorRef<WellNestMessage> wellnessRouter;
    private ActorRef<WellNestMessage> productivityRouter;
    private ActorRef<WellNestMessage> remoteRouter;

    public static Behavior<WellNestMessage> create(
            ActorRef<WellNestMessage> logger,
            ActorRef<WellNestMessage> wellnessRouter,
            ActorRef<WellNestMessage> productivityRouter,
            String nodeRole) {
        return Behaviors.setup(context -> new RouterActor(context, logger, wellnessRouter, productivityRouter, nodeRole));
    }

    private RouterActor(ActorContext<WellNestMessage> context,
                       ActorRef<WellNestMessage> logger,
                       ActorRef<WellNestMessage> wellnessRouter,
                       ActorRef<WellNestMessage> productivityRouter,
                       String nodeRole) {
        super(context);
        this.logger = logger;
        this.wellnessRouter = wellnessRouter;
        this.productivityRouter = productivityRouter;
        this.nodeRole = nodeRole;
        this.intentDetector = new IntentDetector();
        this.remoteRouter = null;
        
        // Subscribe to find remote routers using the existing WellNestServiceKey
        context.getSystem().receptionist().tell(
            Receptionist.subscribe(com.wellnest.WellNestServiceKey.routerKey(), 
            context.messageAdapter(Receptionist.Listing.class, listing -> new RouterListing(listing)))
        );
        
        logger.tell(LogMessage.create(nodeRole, "RouterActor", "INIT", "RouterActor initialized"));
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(UserQuery.class, this::onUserQuery)
            .onMessage(DomainMessage.class, this::onDomainMessage)
            .onMessage(RouterListing.class, this::onRouterListing)
            .onAnyMessage(this::onAnyMessage)
            .build();
    }
    
    private Behavior<WellNestMessage> onRouterListing(RouterListing msg) {
        // Look for remote routers from other nodes
        var routers = msg.listing.getServiceInstances(com.wellnest.WellNestServiceKey.routerKey());
        for (var router : routers) {
            if (!router.equals(getContext().getSelf())) {
                remoteRouter = router;
                logger.tell(LogMessage.create(nodeRole, "RouterActor", "DISCOVERY", 
                    "Found remote router for cross-cluster communication"));
                break;
            }
        }
        return this;
    }

    private Behavior<WellNestMessage> onUserQuery(UserQuery query) {
        String intent = intentDetector.detectIntent(query.query);
        
        logger.tell(LogMessage.create(nodeRole, "RouterActor", "INTENT", 
            String.format("Detected intent: %s for query: %s", intent, query.query)));

        // Route based on intent
        if (intent.equals("wellness")) {
            if (nodeRole.equals("wellness-node") && wellnessRouter != null) {
                // Local routing to wellness
                DomainMessage domainMsg = new DomainMessage(query.userId, query.query, intent, query.replyTo);
                wellnessRouter.tell(domainMsg);
                logger.tell(LogMessage.create(nodeRole, "RouterActor", "LOCAL", "Routed locally to wellness"));
            } else {
                // Cross-cluster routing needed - try to reach wellness node
                tryForwardToWellnessNode(query, intent);
            }
        } else if (intent.equals("productivity")) {
            if (nodeRole.equals("productivity-node") && productivityRouter != null) {
                // Local routing to productivity
                DomainMessage domainMsg = new DomainMessage(query.userId, query.query, intent, query.replyTo);
                productivityRouter.tell(domainMsg);
                logger.tell(LogMessage.create(nodeRole, "RouterActor", "LOCAL", "Routed locally to productivity"));
            } else {
                // Cross-cluster routing needed - try to reach productivity node
                tryForwardToProductivityNode(query, intent);
            }
        } else {
            // Unknown intent - route to local node's specialty
            String localIntent = nodeRole.equals("wellness-node") ? "wellness" : "productivity";
            DomainMessage domainMsg = new DomainMessage(query.userId, query.query, localIntent, query.replyTo);
            if (nodeRole.equals("wellness-node") && wellnessRouter != null) {
                wellnessRouter.tell(domainMsg);
            } else if (nodeRole.equals("productivity-node") && productivityRouter != null) {
                productivityRouter.tell(domainMsg);
            }
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "FALLBACK", 
                String.format("Unknown intent, routing to local %s", localIntent)));
        }
        
        return this;
    }

    private Behavior<WellNestMessage> onDomainMessage(DomainMessage msg) {
        // This handles forwarded messages from other nodes (for future implementation)
        if (msg.domain.equals("wellness") && nodeRole.equals("wellness-node") && wellnessRouter != null) {
            wellnessRouter.tell(msg);
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "RECEIVED", "Received cross-cluster wellness message"));
        } else if (msg.domain.equals("productivity") && nodeRole.equals("productivity-node") && productivityRouter != null) {
            productivityRouter.tell(msg);
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "RECEIVED", "Received cross-cluster productivity message"));
        } else {
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "MISMATCH", 
                String.format("Domain mismatch: %s message on %s node", msg.domain, nodeRole)));
        }
        return this;
    }

    private Behavior<WellNestMessage> onAnyMessage(WellNestMessage msg) {
        logger.tell(LogMessage.create(nodeRole, "RouterActor", "UNKNOWN", 
            String.format("Received unknown message: %s", msg.getClass().getSimpleName())));
        return this;
    }
    
    private void tryForwardToWellnessNode(UserQuery query, String intent) {
        if (remoteRouter != null) {
            // Actually forward the query to the remote wellness node
            DomainMessage forwardMsg = new DomainMessage(query.userId, query.query, intent, query.replyTo);
            remoteRouter.tell(forwardMsg);
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "FORWARD", 
                "Forwarded wellness query to remote wellness node"));
        } else {
            // Fallback if no remote router found
            String message = "I detected this is a wellness query that should be handled by the wellness node. " +
                           "Cross-cluster routing attempted but no remote wellness node found. " +
                           "Please ensure the wellness node is running: '.\\start-node.bat wellness'";
            query.replyTo.tell(UserResponse.success(message));
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "NO_REMOTE", 
                "No remote wellness router available for forwarding"));
        }
    }
    
    private void tryForwardToProductivityNode(UserQuery query, String intent) {
        if (remoteRouter != null) {
            // Actually forward the query to the remote productivity node
            DomainMessage forwardMsg = new DomainMessage(query.userId, query.query, intent, query.replyTo);
            remoteRouter.tell(forwardMsg);
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "FORWARD", 
                "Forwarded productivity query to remote productivity node"));
        } else {
            // Fallback if no remote router found
            String message = "I detected this is a productivity query that should be handled by the productivity node. " +
                           "Cross-cluster routing attempted but no remote productivity node found. " +
                           "Please ensure the productivity node is running: '.\\start-node.bat productivity'";
            query.replyTo.tell(UserResponse.success(message));
            logger.tell(LogMessage.create(nodeRole, "RouterActor", "NO_REMOTE", 
                "No remote productivity router available for forwarding"));
        }
    }
}
