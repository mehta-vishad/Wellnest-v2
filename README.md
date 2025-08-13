# WellNest - Distributed AI Assistant

A two-node Akka Cluster (Typed, Java) that delivers a distributed AI assistant across two distinct domains:

- **Mental Wellness** (Node 1 / role: wellness-node)
- **Academic Productivity** (Node 2 / role: productivity-node)

## 🎯 Critical Requirements Met

### ✅ No Mock Mode - Live LLM Only
- **Zero placeholders or canned responses**
- All user-facing text comes from live OpenAI GPT-4 inference
- On LLM failure: system propagates structured errors (e.g., "LLM error: <reason>")
- No mock/live switching - only live path exists

### ✅ Two-Node Akka Cluster
- **wellness-node** (port 25251): Mental wellness domain
- **productivity-node** (port 25252): Academic productivity domain
- Each node has unique responsibilities and specialized actors
- Shared cluster with cross-domain routing

### ✅ Required Messaging Patterns
- **tell**: LoggerActor receives all system events
- **ask**: Specialized actors → LLMActor for live completions
- **forward**: Cross-cluster routing preserves original sender

### ✅ Actor Architecture
```
RouterActor (per node)
├── Coarse intent detection (wellness vs productivity)
├── Local routing to DomainActor
└── Cross-cluster forwarding

DomainActor (per domain)
├── Fine-grained routing to specialized actors
└── Actor-specific prompt building

Specialized Actors (2-3 per domain)
├── Distinct prompt templates per actor
├── Live LLM integration via ask
└── No fabricated content

Common Actors
├── LLMActor: Live OpenAI integration
└── LoggerActor: Structured logging (no secrets)
```

## 🧠 Mental Wellness Node (wellness-node)

### Actors
- **WellnessDomainActor**: Fine-grained routing coordinator
- **JournalingActor**: Reflective journaling prompts (warm, 2-4 sentences)
- **MindfulnessActor**: Breathing/mindfulness exercises (step-based, <120 words)
- **MoodTrackerActor**: Mood inference and LLM-generated summaries

### Routing Examples
- "I can't focus; my chest feels tight" → **MindfulnessActor**
- "I'm overwhelmed and want to reflect" → **JournalingActor**
- "What mood have I been in lately?" → **MoodTrackerActor**

## 📚 Academic Productivity Node (productivity-node)

### Actors
- **ProductivityDomainActor**: Fine-grained routing coordinator
- **PlannerActor**: Time-segmented study plans with checkpoints
- **DeadlineActor**: Deadline-driven preparation strategies
- **StudyTipActor**: Learning techniques (active recall, spaced repetition)

### Routing Examples
- "Make me a 3-day crash plan for DP" → **PlannerActor**
- "Midterm on Friday; I panic when I study" → **DeadlineActor**
- "Best way to learn graphs quickly?" → **StudyTipActor**

## 🚀 Quick Start

### Prerequisites
```bash
# Required: OpenAI API Key in .env file
# Create a .env file in the project root:
echo "OPENAI_API_KEY=your_api_key_here" > .env

# Java 17+ and Maven
java -version
mvn -version
```

### Start Cluster

**Terminal 1 - Wellness Node:**
```bash
./start-node.sh wellness
# or on Windows: start-node.bat wellness
```

**Terminal 2 - Productivity Node:**
```bash
./start-node.sh productivity  
# or on Windows: start-node.bat productivity
```

### Manual Start (Alternative)
```bash
# Wellness Node
mvn exec:java -Dexec.mainClass="com.wellnest.WellNestApplication" -Dexec.args="wellness-node"

# Productivity Node  
mvn exec:java -Dexec.mainClass="com.wellnest.WellNestApplication" -Dexec.args="productivity-node"
```

## 📝 Example Interactions

### Cross-Domain Stress + Exam
```
Input: "I'm too stressed to study for my exam next week."
→ Wellness Router detects "study" + "exam" 
→ Forwards to Productivity Router (preserves sender)
→ Productivity Domain → PlannerActor 
→ Ask LLMActor with exam-focused prompt
→ Returns live LLM study plan
```

### Local Mindfulness
```
Input: "Give me a 1-minute breathing exercise."
→ Wellness Router → Wellness Domain → MindfulnessActor
→ Ask LLMActor with mindfulness-specific prompt
→ Returns live LLM breathing steps
```

### Study Tips vs Plan
```
Input: "Best quick way to revise recursion today?"
→ Productivity Router → Productivity Domain → StudyTipActor
→ Ask LLMActor with technique-focused prompt  
→ Returns live LLM learning advice
```

## 🔧 Architecture Details

### Intent Detection (Router Level)
```java
// Coarse patterns for cross-domain routing
wellness: "stress|anxiety|mood|feeling|journal|mindful|breath"
productivity: "study|plan|deadline|exam|learn|tip|focus"
```

### Fine-Grained Routing (Domain Level)
```java
// Wellness fine-routing
journaling: "journal|reflect|overwhelm|want to|feeling"
mindfulness: "breath|meditation|calm|exercise|chest|tight"
mood: "mood|lately|recent|track|how.*been"

// Productivity fine-routing  
planner: "plan|schedule|\\d+.*day|crash.*plan|time.*block"
deadline: "deadline|exam|midterm|due|friday|monday|next.*week"
studytip: "tip|best.*way|how.*to|technique|method|quick"
```

### Distinct Prompt Templates

**JournalingActor:**
```
Generate 2-4 thoughtful sentences for emotional processing.
Warm, supportive tone. Include actionable journaling seed.
Under 100 words. Guide self-discovery, avoid direct advice.
```

**MindfulnessActor:**
```
Provide clear, numbered breathing/mindfulness steps.
Under 120 words. Calm tone. Include time estimates.
Safety-aware. Accessible for beginners.
```

**PlannerActor:**
```
Create time-segmented plans with milestones and checkpoints.
Include breaks, review sessions. Realistic and achievable.
Specific activities, not just topics. Under 200 words.
```

## 📊 Logging & Observability

### Structured Logs (via tell)
- **INGRESS**: Query received by RouterActor
- **INTENT_DETECTION**: Local vs remote domain classification
- **LOCAL_ROUTE**: Routing to local domain actor
- **FORWARD**: Cross-cluster message forwarding
- **SPECIALIST_SELECTED**: Fine-grained actor selection
- **LLM_REQUEST**: Request sent to OpenAI
- **LLM_SUCCESS/ERROR**: OpenAI response status

### Security
- No API keys or sensitive prompts in logs
- Only metadata and result status logged
- Structured format with timestamps and actor names

## 🔗 Inter-Node Communication

### Cluster Configuration
```
Seed Nodes: 
- akka://WellNestCluster@127.0.0.1:25251 (wellness)
- akka://WellNestCluster@127.0.0.1:25252 (productivity)

Split Brain Resolver: keep-majority
```

### Message Flow
1. **UserQuery** → RouterActor (local or remote)
2. **DomainMessage** → DomainActor (fine routing)
3. **LLMRequest** → LLMActor (ask pattern)
4. **LLMResponse** → Specialized Actor → User
5. **LogMessage** → LoggerActor (tell pattern)

## 🛠️ Build & Test

### Compile
```bash
mvn clean compile
```

### Package
```bash
mvn clean package
```

### Run Tests
```bash
mvn test
```

## 🎭 Error Handling

### LLM Failures
- Network errors: "LLM error: Network error: <details>"
- Auth errors: "LLM error: HTTP 401"  
- Rate limits: "LLM error: HTTP 429"
- **No fabricated content** - always propagate real error

### Cluster Failures
- Remote node down: "Remote domain unavailable"
- Router not found: Retry with backoff
- **Graceful degradation** with error logging

## 🔍 Verification

### Cross-Domain Forward
```bash
# On wellness node, send productivity query:
> "Make me a study plan for algorithms"
# Logs show: FORWARD → productivity-node → PlannerActor → LLM
```

### LLM Ask Pattern
```bash
# Any query triggers:
# SpecializedActor → ask(LLMActor) → OpenAI → response
# Check logs for LLM_REQUEST and LLM_SUCCESS/ERROR
```

### Tell Logging
```bash
# Every action logged via tell:
# INGRESS → INTENT_DETECTION → ROUTE → LLM_REQUEST → LLM_SUCCESS
```

## 📋 Team Development

### Project Structure
```
src/main/java/com/wellnest/
├── WellNestApplication.java     # Main cluster setup
├── WellNestCLI.java            # Terminal interface
├── messages/                   # Message protocols
├── actors/                     # Common actors
├── actors/wellness/            # Wellness domain actors
└── actors/productivity/        # Productivity domain actors
```

### Two-Person Split
- **Person A**: Wellness domain + CLI + common actors
- **Person B**: Productivity domain + cluster setup + error handling

## 🌟 Success Criteria Met

✅ **Two-node Akka Cluster**: wellness-node + productivity-node  
✅ **Domain-specific actors**: 6 specialized actors with distinct prompts  
✅ **Message patterns**: tell/ask/forward all demonstrated  
✅ **Live LLM only**: OpenAI GPT-4, no mock mode, proper error handling  
✅ **Cross-cluster routing**: RouterActor forwards preserve sender  
✅ **Structured logging**: All events via tell to LoggerActor  
✅ **Terminal interface**: CLI sends queries, prints live LLM responses  
✅ **Error transparency**: "LLM error: <reason>" on failures  

**WellNest delivers exactly what was specified: a production-ready distributed AI assistant with live LLM integration and proper Akka cluster architecture.**
