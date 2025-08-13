package com.wellnest;

import com.wellnest.actors.LLMActor;
import com.wellnest.actors.LoggerActor;
import com.wellnest.actors.RouterActor;
import com.wellnest.actors.productivity.DeadlineActor;
import com.wellnest.actors.productivity.PlannerActor;
import com.wellnest.actors.productivity.ProductivityDomainActor;
import com.wellnest.actors.productivity.StudyTipActor;
import com.wellnest.actors.wellness.JournalingActor;
import com.wellnest.actors.wellness.MindfulnessActor;
import com.wellnest.actors.wellness.MoodTrackerActor;
import com.wellnest.actors.wellness.WellnessDomainActor;
import com.wellnest.messages.WellNestMessage;
import io.github.cdimascio.dotenv.Dotenv;

import akka.actor.typed.ActorRef;
import akka.actor.typed.ActorSystem;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.receptionist.Receptionist;

/**
 * Main application class for WellNest distributed AI assistant
 * Supports two-node cluster configuration
 */
public class WellNestApplication {
    
    public static void main(String[] args) {
        // Load .env file
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        
        if (args.length < 1) {
            System.out.println("Usage: java -jar wellnest.jar <node-role> [port]");
            System.out.println("  node-role: wellness-node or productivity-node");
            System.out.println("  port: cluster port (default: 25251 for wellness, 25252 for productivity)");
            System.exit(1);
        }
        
        String nodeRole = args[0];
        int port = args.length > 1 ? Integer.parseInt(args[1]) : getDefaultPort(nodeRole);
        
        if (!nodeRole.equals("wellness-node") && !nodeRole.equals("productivity-node")) {
            System.err.println("Invalid node role. Use 'wellness-node' or 'productivity-node'");
            System.exit(1);
        }
        
        // Check for OpenAI API key from .env or environment
        String apiKey = dotenv.get("OPENAI_API_KEY");
        if (apiKey == null) {
            apiKey = System.getenv("OPENAI_API_KEY");
        }
        if (apiKey == null || apiKey.trim().isEmpty()) {
            System.err.println("Error: OPENAI_API_KEY not found in .env file or environment variables");
            System.exit(1);
        }
        
        // Set the API key as system property for actors to access
        System.setProperty("OPENAI_API_KEY", apiKey);
        
        System.setProperty("akka.remote.artery.canonical.port", String.valueOf(port));
        System.setProperty("akka.cluster.roles.0", nodeRole);
        
        ActorSystem<WellNestMessage> system = ActorSystem.create(
            WellNestGuardian.create(nodeRole), 
            "WellNestCluster"
        );
        
        System.out.println("=".repeat(60));
        System.out.println("WellNest Distributed AI Assistant");
        System.out.println("Node: " + nodeRole);
        System.out.println("Port: " + port);
        System.out.println("=".repeat(60));
        
        // Start CLI interface in a separate thread
        new Thread(() -> {
            try {
                Thread.sleep(3000); // Wait for cluster to initialize
                new WellNestCLI(system, nodeRole).start();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }
    
    private static int getDefaultPort(String nodeRole) {
        return nodeRole.equals("wellness-node") ? 25251 : 25252;
    }
    
    /**
     * Guardian actor that initializes the actor system based on node role
     */
    public static class WellNestGuardian {
        
        public static Behavior<WellNestMessage> create(String nodeRole) {
            return Behaviors.setup(context -> {
                // Create logger first
                ActorRef<WellNestMessage> logger = context.spawn(
                    LoggerActor.create(nodeRole), "logger");
                
                // Create LLM actor
                ActorRef<WellNestMessage> llmActor = context.spawn(
                    LLMActor.create(logger, nodeRole), "llm");
                
                ActorRef<WellNestMessage> domainActor;
                ActorRef<WellNestMessage> remoteRouter = null; // Will be set up via cluster
                
                if (nodeRole.equals("wellness-node")) {
                    // Create wellness specialized actors
                    ActorRef<WellNestMessage> journalingActor = context.spawn(
                        JournalingActor.create(logger, llmActor), "journaling");
                    ActorRef<WellNestMessage> mindfulnessActor = context.spawn(
                        MindfulnessActor.create(logger, llmActor), "mindfulness");
                    ActorRef<WellNestMessage> moodTrackerActor = context.spawn(
                        MoodTrackerActor.create(logger, llmActor), "mood-tracker");
                    
                    // Create wellness domain actor
                    domainActor = context.spawn(
                        WellnessDomainActor.create(logger, journalingActor, mindfulnessActor, moodTrackerActor),
                        "wellness-domain");
                } else {
                    // Create productivity specialized actors
                    ActorRef<WellNestMessage> plannerActor = context.spawn(
                        PlannerActor.create(logger, llmActor), "planner");
                    ActorRef<WellNestMessage> deadlineActor = context.spawn(
                        DeadlineActor.create(logger, llmActor), "deadline");
                    ActorRef<WellNestMessage> studyTipActor = context.spawn(
                        StudyTipActor.create(logger, llmActor), "study-tip");
                    
                    // Create productivity domain actor
                    domainActor = context.spawn(
                        ProductivityDomainActor.create(logger, plannerActor, deadlineActor, studyTipActor),
                        "productivity-domain");
                }
                
                // Create router actor
                ActorRef<WellNestMessage> wellnessRouter = null;
                ActorRef<WellNestMessage> productivityRouter = null;
                
                if (nodeRole.equals("wellness-node")) {
                    wellnessRouter = domainActor;
                } else {
                    productivityRouter = domainActor;
                }
                
                ActorRef<WellNestMessage> router = context.spawn(
                    RouterActor.create(logger, wellnessRouter, productivityRouter, nodeRole), "router");
                
                // Store router reference for CLI access
                context.getSystem().receptionist().tell(
                    Receptionist.register(WellNestServiceKey.routerKey(), router));
                
                logger.tell(com.wellnest.messages.Messages.LogMessage.create(
                    nodeRole, "WellNestGuardian", "SYSTEM_READY", 
                    "WellNest node initialized and ready"));
                
                return Behaviors.empty();
            });
        }
    }
}
