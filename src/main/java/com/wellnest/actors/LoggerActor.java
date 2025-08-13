package com.wellnest.actors;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import com.wellnest.messages.Messages.LogMessage;
import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

/**
 * LoggerActor receives tell logs for all system events
 * Structured logging with no secrets exposure
 */
public class LoggerActor extends AbstractBehavior<WellNestMessage> {
    
    private final String nodeRole;
    private final DateTimeFormatter formatter;
    private long messageCount = 0;

    public static Behavior<WellNestMessage> create(String nodeRole) {
        return Behaviors.setup(context -> new LoggerActor(context, nodeRole));
    }

    private LoggerActor(ActorContext<WellNestMessage> context, String nodeRole) {
        super(context);
        this.nodeRole = nodeRole;
        this.formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault());
        
        getContext().getLog().info("LoggerActor started for node: {}", nodeRole);
    }

    @Override
    public Receive<WellNestMessage> createReceive() {
        return newReceiveBuilder()
            .onMessage(LogMessage.class, this::handleLogMessage)
            .build();
    }

    private Behavior<WellNestMessage> handleLogMessage(LogMessage message) {
        messageCount++;
        
        String timestamp = formatter.format(Instant.ofEpochMilli(message.timestamp));
        String logEntry = String.format("[%s] [%s:%s] %s -> %s | %s", 
            timestamp,
            message.nodeRole,
            nodeRole,
            message.actorName,
            message.messageType,
            message.details);
            
        // Log to console and internal logger
        System.out.println(logEntry);
        getContext().getLog().info("#{} {}", messageCount, logEntry);
        
        return Behaviors.same();
    }
}
