package com.wellnest;

import java.time.Duration;
import java.util.Scanner;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import com.wellnest.messages.Messages.*;
import com.wellnest.messages.Messages.UserQuery;
import com.wellnest.messages.Messages.UserResponse;
import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.ActorRef;
import akka.actor.typed.ActorSystem;
import akka.actor.typed.javadsl.AskPattern;
import akka.actor.typed.receptionist.Receptionist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Command Line Interface for WellNest
 * Allows users to interact with the distributed AI assistant
 */
public class WellNestCLI {
    
    private static final Logger logger = LoggerFactory.getLogger(WellNestCLI.class);
    
    private final ActorSystem<WellNestMessage> system;
    private final String nodeRole;
    private ActorRef<WellNestMessage> router;
    
    public WellNestCLI(ActorSystem<WellNestMessage> system, String nodeRole) {
        this.system = system;
        this.nodeRole = nodeRole;
    }
    
    public void start() {
        logger.info("🤖 WellNest AI Assistant Ready!");
        logger.info("Connected to: {}", nodeRole);
        logger.info("");
        logger.info("Examples:");
        logger.info("  Wellness: \"I can't focus; my chest feels tight\"");
        logger.info("  Wellness: \"I'm overwhelmed and want to reflect\"");
        logger.info("  Productivity: \"Make me a 3-day crash plan for DP\"");
        logger.info("  Productivity: \"Best way to learn graphs quickly?\"");
        logger.info("");
        logger.info("Type 'quit' to exit");
        logger.info("");
        
        // Find router actor
        findRouter();
        
        try (Scanner scanner = new Scanner(System.in)) {
            String userId = "user-" + System.currentTimeMillis();
            
            while (true) {
                System.out.print("> ");
                String input = scanner.nextLine().trim();
                
                if (input.isEmpty()) {
                    continue;
                }
                
                if ("quit".equalsIgnoreCase(input) || "exit".equalsIgnoreCase(input)) {
                    logger.info("Goodbye!");
                    break;
                }
                
                if (router == null) {
                    logger.warn("⚠️  Router not available. Retrying...");
                    findRouter();
                    continue;
                }
                
                try {
                    processQuery(userId, input);
                } catch (Exception e) {
                    logger.error("❌ Error: {}", e.getMessage());
                }
            }
        }
        
        system.terminate();
    }
    
    private void findRouter() {
        try {
            CompletionStage<Receptionist.Listing> future = AskPattern.ask(
                system.receptionist(),
                ref -> Receptionist.find(WellNestServiceKey.routerKey(), ref),
                Duration.ofSeconds(5),
                system.scheduler()
            );
            
            Receptionist.Listing listing = future.toCompletableFuture().get(5, TimeUnit.SECONDS);
            if (!listing.getServiceInstances(WellNestServiceKey.routerKey()).isEmpty()) {
                router = listing.getServiceInstances(WellNestServiceKey.routerKey()).iterator().next();
                logger.info("✅ Connected to router");
            } else {
                logger.warn("⚠️  Router not found");
            }
        } catch (Exception e) {
            logger.warn("⚠️  Failed to find router: {}", e.getMessage());
        }
    }
    
    private void processQuery(String userId, String query) {
        try {
            CompletionStage<WellNestMessage> future = AskPattern.ask(
                router,
                ref -> new UserQuery(userId, query, ref),
                Duration.ofSeconds(30),
                system.scheduler()
            );
            
            WellNestMessage response = future.toCompletableFuture().get(30, TimeUnit.SECONDS);
            
            if (response instanceof UserResponse userResp) {
                if (userResp.isError) {
                    System.out.println("❌ " + userResp.content);
                } else {
                    System.out.println("🤖 " + userResp.content);
                }
            } else {
                System.out.println("⚠️  Unexpected response type");
            }
            
        } catch (Exception e) {
            System.out.println("❌ Request failed: " + e.getMessage());
        }
    }
}
