package com.wellnest.messages;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import akka.actor.typed.ActorRef;

/**
 * Base protocol for all messages in the WellNest system
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = UserQuery.class, name = "user-query"),
    @JsonSubTypes.Type(value = LLMRequest.class, name = "llm-request"),
    @JsonSubTypes.Type(value = LLMResponse.class, name = "llm-response"),
    @JsonSubTypes.Type(value = LogMessage.class, name = "log-message"),
    @JsonSubTypes.Type(value = DomainMessage.class, name = "domain-message")
})
public interface WellNestMessage {
}

/**
 * User query message from CLI
 */
class UserQuery implements WellNestMessage {
    public final String userId;
    public final String query;
    public final ActorRef<WellNestMessage> replyTo;

    @JsonCreator
    public UserQuery(@JsonProperty("userId") String userId, 
                    @JsonProperty("query") String query,
                    @JsonProperty("replyTo") ActorRef<WellNestMessage> replyTo) {
        this.userId = userId;
        this.query = query;
        this.replyTo = replyTo;
    }
}

/**
 * Request to LLM Actor
 */
class LLMRequest implements WellNestMessage {
    public final String prompt;
    public final String userContext;
    public final String actorType;
    public final ActorRef<WellNestMessage> replyTo;

    @JsonCreator
    public LLMRequest(@JsonProperty("prompt") String prompt,
                     @JsonProperty("userContext") String userContext,
                     @JsonProperty("actorType") String actorType,
                     @JsonProperty("replyTo") ActorRef<WellNestMessage> replyTo) {
        this.prompt = prompt;
        this.userContext = userContext;
        this.actorType = actorType;
        this.replyTo = replyTo;
    }
}

/**
 * Response from LLM Actor
 */
class LLMResponse implements WellNestMessage {
    public final boolean success;
    public final String content;
    public final String error;

    @JsonCreator
    public LLMResponse(@JsonProperty("success") boolean success,
                      @JsonProperty("content") String content,
                      @JsonProperty("error") String error) {
        this.success = success;
        this.content = content;
        this.error = error;
    }

    public static LLMResponse success(String content) {
        return new LLMResponse(true, content, null);
    }

    public static LLMResponse error(String error) {
        return new LLMResponse(false, null, error);
    }
}

/**
 * Log message for LoggerActor
 */
class LogMessage implements WellNestMessage {
    public final String nodeRole;
    public final String actorName;
    public final String messageType;
    public final String details;
    public final long timestamp;

    @JsonCreator
    public LogMessage(@JsonProperty("nodeRole") String nodeRole,
                     @JsonProperty("actorName") String actorName,
                     @JsonProperty("messageType") String messageType,
                     @JsonProperty("details") String details,
                     @JsonProperty("timestamp") long timestamp) {
        this.nodeRole = nodeRole;
        this.actorName = actorName;
        this.messageType = messageType;
        this.details = details;
        this.timestamp = timestamp;
    }

    public static LogMessage create(String nodeRole, String actorName, String messageType, String details) {
        return new LogMessage(nodeRole, actorName, messageType, details, System.currentTimeMillis());
    }
}

/**
 * Domain-specific message for routing to specialized actors
 */
class DomainMessage implements WellNestMessage {
    public final String userId;
    public final String query;
    public final String domain;
    public final ActorRef<WellNestMessage> replyTo;

    @JsonCreator
    public DomainMessage(@JsonProperty("userId") String userId,
                        @JsonProperty("query") String query,
                        @JsonProperty("domain") String domain,
                        @JsonProperty("replyTo") ActorRef<WellNestMessage> replyTo) {
        this.userId = userId;
        this.query = query;
        this.domain = domain;
        this.replyTo = replyTo;
    }
}
