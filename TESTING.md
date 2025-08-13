# WellNest Testing Guide

## Setup

1. **Set OpenAI API Key:**
```bash
export OPENAI_API_KEY=your_api_key_here
```

2. **Start Both Nodes:**

Terminal 1 - Wellness Node:
```bash
./start-node.sh wellness
```

Terminal 2 - Productivity Node:
```bash
./start-node.sh productivity
```

## Test Scenarios

### 1. Cross-Domain Forward (Stress + Exam)
**Input:** "I'm too stressed to study for my exam next week."
**Expected:** 
- Wellness Router detects "study" + "exam"
- Forwards to Productivity Router 
- Routes to PlannerActor
- Returns live LLM study plan

**Log Verification:**
```
[wellness-node] RouterActor FORWARD -> Forwarding to remote node for productivity domain
[productivity-node] RouterActor REMOTE_INGRESS -> Received forwarded message
[productivity-node] ProductivityDomainActor SPECIALIST_SELECTED -> Selected PlannerActor
[productivity-node] LLMActor LLM_SUCCESS -> OpenAI response received
```

### 2. Local Mindfulness
**Input:** "Give me a 1-minute breathing exercise."
**Expected:**
- Wellness Router routes locally
- MindfulnessActor selected
- Returns step-by-step breathing guide

**Log Verification:**
```
[wellness-node] RouterActor LOCAL_ROUTE -> Routing locally to wellness domain
[wellness-node] WellnessDomainActor SPECIALIST_SELECTED -> Selected MindfulnessActor
[wellness-node] MindfulnessActor LLM_SUCCESS -> Mindfulness exercise generated
```

### 3. Study Tips vs Plan
**Input:** "Best quick way to revise recursion today?"
**Expected:**
- Productivity Router routes locally
- StudyTipActor selected (not PlannerActor)
- Returns learning technique advice

### 4. LLM Error Handling
**Test:** Temporarily set invalid OPENAI_API_KEY
**Input:** Any query
**Expected:** "LLM error: HTTP 401" (no fabricated content)

### 5. Mood Tracking
**Input 1:** "I feel anxious about everything lately"
**Input 2:** "What mood have I been in lately?"
**Expected:**
- First: MoodTrackerActor logs mood, returns empathetic response
- Second: Returns LLM summary of recent mood patterns

### 6. Deadline Strategy
**Input:** "Midterm on Friday; I panic when I study"
**Expected:**
- DeadlineActor selected
- Returns both deadline prep AND stress management advice

## Messaging Pattern Verification

### Tell Pattern (LoggerActor)
Every action should generate logs:
- INGRESS: Query received
- INTENT_DETECTION: Local vs remote classification  
- FORWARD: Cross-cluster routing
- SPECIALIST_SELECTED: Fine-grained actor choice
- LLM_REQUEST/SUCCESS/ERROR: OpenAI interaction

### Ask Pattern (LLM Requests)
Each specialized actor → LLMActor:
```
JournalingActor -> ask(LLMActor) -> OpenAI -> response
MindfulnessActor -> ask(LLMActor) -> OpenAI -> response
etc.
```

### Forward Pattern (Cross-Cluster)
RouterActor preserves original sender:
```
UserQuery -> WellnessRouter -> [forward] -> ProductivityRouter -> Domain -> Specialist -> LLM -> UserResponse
```

## Expected Prompt Variations

### JournalingActor
- Warm, reflective tone
- 2-4 sentences
- Journaling seeds
- Under 100 words

### MindfulnessActor  
- Step-by-step instructions
- Under 120 words
- Time estimates included
- Safety-aware language

### PlannerActor
- Time-segmented plans
- Clear milestones
- Includes breaks
- Under 200 words

### DeadlineActor
- Time-sensitive strategies
- Stress management when mentioned
- Realistic timelines

### StudyTipActor
- Evidence-based techniques
- Subject-specific advice
- Under 120 words

### MoodTrackerActor
- Empathetic reflections
- Non-diagnostic language
- Pattern recognition

## Cluster Health Checks

1. **Both nodes should join cluster:**
```
Cluster(akka://WellNestCluster) - Welcome from [akka://WellNestCluster@127.0.0.1:25251]
```

2. **Service discovery working:**
```
✅ Connected to router
```

3. **Cross-domain routing functional:**
Send productivity query to wellness node CLI - should work seamlessly

## Common Issues

### "Router not available"
- Wait 3-5 seconds for cluster initialization
- Check both nodes are running
- Verify ports 25251/25252 are free

### "LLM error: Network error"
- Check OPENAI_API_KEY is set
- Verify internet connectivity
- Check OpenAI API status

### "Remote domain unavailable"  
- Other node may be down
- Check cluster logs for connectivity
- Restart both nodes if needed
