<!-- Use this file to provide workspace-specific custom instructions to Copilot. For more details, visit https://code.visualstudio.com/docs/copilot/copilot-customization#_use-a-githubcopilotinstructionsmd-file -->

# WellNest Distributed AI Assistant

This is a Java Akka Cluster project implementing a distributed AI assistant with two nodes:
- Wellness Node: Mental health and wellness support
- Productivity Node: Academic productivity assistance

## Architecture Guidelines

### Actor System
- Use Akka Typed actors exclusively
- Follow tell/ask/forward patterns as specified
- Implement proper error handling without mock modes
- All LLM calls must be live (no placeholders)

### Message Protocols
- All messages implement WellNestMessage interface
- Use Jackson serialization for cluster communication
- Maintain immutable message structures

### LLM Integration
- Only live OpenAI API calls (no mock mode)
- Proper error propagation ("LLM error: <reason>")
- Different prompt templates per specialized actor
- No fabricated content on failures

### Logging
- Structured logging via tell to LoggerActor
- No secrets in logs (API keys, full prompts)
- Include actor names, message types, timestamps

### Domain Separation
- Wellness: JournalingActor, MindfulnessActor, MoodTrackerActor
- Productivity: PlannerActor, DeadlineActor, StudyTipActor
- Each actor has distinct prompt templates and purposes

### Cross-Cluster Communication
- RouterActor handles intent detection and forwarding
- Use forward to preserve original sender
- Graceful handling of remote node failures
