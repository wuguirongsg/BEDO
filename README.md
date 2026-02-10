# BEDO — Bio-Evolutionary Digital Organism

**A cognitive AI system fusing Spiking Neural Networks (SNN) with Large Language Models (LLM).**

[中文文档](README_cn.md)

BEDO is not a traditional AI algorithm — it is a **digital ecosystem with metabolic pressure, evolutionary drive, and hierarchical cognition**. It simulates multiple biological brain mechanisms (neurons, synapses, dopamine, evolutionary selection, conditioned reflexes) to achieve continuous autonomous learning and evolution.

> **Core philosophy: Don't replace LLM with SNN — use SNN to take over 90% of LLM's repetitive workload.**

---

## System Architecture

**52 Java files** across **10 packages**, approximately **12,000+ lines of code**.

```mermaid
graph TD
    CLI["cli<br/>BEDOShell"] --> ENGINE["engine<br/>11 classes"]
    ENGINE --> CORE["core<br/>5 classes"]
    ENGINE --> GATEWAY["gateway<br/>2 classes"]
    ENGINE --> LLM["llm<br/>4 classes"]
    ENGINE --> MEMORY["memory<br/>7 classes"]
    ENGINE --> BRIDGE["bridge<br/>2 classes"]
    ENGINE --> REFLEX["reflex<br/>4 classes"]
    ENGINE --> GRAPH["graph<br/>6 classes"]
    ENGINE --> PERSIST["persistence<br/>1 class"]
    ENGINE --> CONFIG["config<br/>1 class"]
    BRIDGE --> CORE
    BRIDGE --> ENGINE
    REFLEX --> CORE
    REFLEX --> ENGINE
    MEMORY --> LLM
    LLM --> MEMORY

    style CLI fill:#4CAF50
    style ENGINE fill:#FF5722
    style CORE fill:#2196F3
    style GATEWAY fill:#9C27B0
    style LLM fill:#FF9800
    style MEMORY fill:#00BCD4
    style BRIDGE fill:#E91E63
    style REFLEX fill:#795548
    style GRAPH fill:#607D8B
    style PERSIST fill:#8BC34A
    style CONFIG fill:#FFC107
```

### Package Responsibilities

| Package       | Key Classes                                                                                   | Responsibility                                                 |
| ------------- | --------------------------------------------------------------------------------------------- | -------------------------------------------------------------- |
| `core`        | `Neuron`, `Synapse`, `BrainRegion`, `RawSensoryEncoder`, `SequenceMemory`, `TemporalBuffer`   | SNN primitives (LIF model, STDP, synaptic plasticity)          |
| `engine`      | `CognitiveCore`, `BEDOSystem`, `DopamineModulator`, `PriceEvolutionEngine`, etc. (11 classes) | Cognitive orchestration, learning mechanisms, evolution engine |
| `gateway`     | `SemanticEncoder`, `UniversalSensoryGateway`                                                  | Input encoding (keywords/sentiment → neural currents)          |
| `llm`         | `GeminiClient`, `SemanticEncoder`, `OutputTranslator`, `EntityExtractor`                      | LLM API, embeddings, output translation                        |
| `memory`      | `VectorStore`, `MilvusVectorStore`, `ConsolidationManager`, etc. (7 classes)                  | Vector memory storage and consolidation                        |
| `bridge`      | `BridgeProtocol`, `LimbicSystem`                                                              | SNN ↔ LLM bridging, emotional state                            |
| `reflex`      | `ReflexManager`, `ReflexOutputNeuron`, `ReflexResult`, `ReflexStorage`                        | Fast reflex pathway                                            |
| `graph`       | `KnowledgeGraph`, `Neo4jKnowledgeGraph`, `CausalReasoner`, etc. (6 classes)                   | Knowledge graph and causal reasoning                           |
| `persistence` | `BrainPersistence`                                                                            | Synaptic weight serialization and persistence                  |
| `config`      | `BEDOConfig`                                                                                  | Centralized configuration (singleton)                          |
| `cli`         | `BEDOShell`                                                                                   | Interactive command-line interface                             |

### Data Flow

```mermaid
sequenceDiagram
    participant User
    participant Shell as BEDOShell
    participant Core as CognitiveCore
    participant Reflex as ReflexManager
    participant Encoder as SemanticEncoder
    participant SNN as BEDOSystem
    participant Bridge as BridgeProtocol
    participant LLM as GeminiClient
    participant Memory as VectorStore
    participant Graph as KnowledgeGraph

    User->>Shell: Text input
    Shell->>Core: processText(input)
    Core->>Reflex: tryReflex(input)
    alt Reflex triggered (high confidence)
        Reflex-->>Core: ReflexResult (direct response)
    else Reflex not triggered
        Core->>Encoder: encode(input) → neural currents
        Core->>SNN: tick(currents) → spike patterns
        Core->>Bridge: process(context, uncertainty)
        Bridge->>LLM: analyze(context)
        LLM-->>Bridge: LLM response
        Core->>Memory: store/retrieve memories
        Core->>Graph: store knowledge relations
    end
    Core-->>Shell: Response text
    Shell-->>User: Display response
```

### Architecture Strengths

| Aspect                      | Details                                                                                                              |
| --------------------------- | -------------------------------------------------------------------------------------------------------------------- |
| **Biomorphic Design**       | Faithful modeling of LIF neurons, STDP, dopamine/reward signals, and evolutionary selection                          |
| **Multi-paradigm Learning** | Hebbian learning, STDP, dopamine reinforcement, Price Equation evolution, Pavlovian conditioning, imitation learning |
| **Storage Abstraction**     | `VectorStore` and `KnowledgeGraph` use clean interface + implementation pattern                                      |
| **SNN-LLM Separation**      | Bridge protocol decides when to escalate from "instinctive" SNN to "rational" LLM                                    |
| **Reflex System**           | Bypasses LLM at high confidence — reducing latency and API costs                                                     |
| **Persistence**             | `BrainPersistence` enables cross-session learning continuity                                                         |

---

## Known Architecture Issues

### 🔴 Critical

**`CognitiveCore` God Class** — 694 lines, ~38 methods, directly references 10+ subsystems. No subsystem can be independently tested, extended, or modified.\
→ **Suggestion:** Split into pipeline stages (`InputPipeline`, `ProcessingPipeline`, `OutputPipeline`) or use an event bus pattern to decouple subsystems.

**Duplicate `SemanticEncoder` classes** — `gateway.SemanticEncoder` (keyword/sentiment → features, static methods) and `llm.SemanticEncoder` (text → embedding via Gemini API) have entirely different functionality but share the same name.\
→ **Suggestion:** Rename `gateway.SemanticEncoder` to `KeywordFeatureEncoder` and define a common `Encoder` interface.

### 🟡 Notable

- **`engine` package overload** — 11 classes mixing orchestrator, learning engines, and exploration modules. Should be split into `learning` and `exploration` sub-packages.
- **Missing interfaces for key abstractions** — `LLMClient`, `Encoder`, `ReflexEngine`, `EvolutionEngine` are all concrete classes with no interface abstraction, preventing substitution and isolated testing.
- **Tight coupling and circular references** — `LimbicSystem` ↔ `BEDOSystem` reference each other; `OutputTranslator` has cross-package setter dependencies; `MemoryReplayEngine` reaches across `engine` → `llm` → `memory`.

### 🟢 Minor

- **Hardcoded debug statements** — `System.out.println` calls scattered in production code; should be replaced with SLF4J logging.
- **Thread safety** — `BEDOConfig` singleton lacks synchronization; `Neuron` and `Synapse` are mutable objects without synchronization.

### Refactoring Priorities

| Priority | Issue                               | Effort | Impact                              |
| -------- | ----------------------------------- | ------ | ----------------------------------- |
| **P0**   | Break up `CognitiveCore` God Class  | High   | Unblocks all subsequent development |
| **P0**   | Resolve duplicate `SemanticEncoder` | Low    | Eliminates naming confusion         |
| **P1**   | Define `LLMClient` interface        | Medium | Enables model switching             |
| **P1**   | Split `engine` into sub-packages    | Low    | Improves readability                |
| **P2**   | `System.out.println` → SLF4J        | Low    | Better observability                |
| **P2**   | `BEDOConfig` thread safety          | Low    | Prevents race conditions            |
| **P3**   | Break circular dependencies         | Medium | Cleaner dependency graph            |

---

## SNN Capability Roadmap

### SNN vs LLM Positioning

| Dimension            | SNN (Spiking Neural Network)                                   | LLM (Large Language Model)                                   |
| -------------------- | -------------------------------------------------------------- | ------------------------------------------------------------ |
| **Compute Paradigm** | Event-driven (compute only on spikes)                          | Matrix operations (full inference each time)                 |
| **Core Strengths**   | Temporal pattern recognition, online learning, ultra-low power | Semantic understanding, logical reasoning, knowledge breadth |
| **Response Time**    | Microseconds (direct synaptic)                                 | Seconds (API call)                                           |
| **Learning Mode**    | Continuous (STDP / dopamine / evolution)                       | Pre-training + fine-tuning (offline)                         |
| **Best For**         | High-frequency, repetitive, low-latency, streaming data        | Low-frequency, complex, reasoning-intensive tasks            |

### Capability Levels

```mermaid
graph LR
    L1["L1: Exact Reflex<br/>✅ Implemented"] --> L2["L2: Semantic Generalization<br/>🎯 Highest ROI"]
    L2 --> L3["L3: Temporal Pattern Recognition<br/>Killer Feature"]
    L3 --> L4["L4: Multimodal Fusion<br/>IoT / Industrial"]
    L4 --> L5["L5: Autonomous Evolution<br/>Ultimate Form"]

    style L1 fill:#4CAF50
    style L2 fill:#FF9800
    style L3 fill:#2196F3
    style L4 fill:#9C27B0
    style L5 fill:#E91E63
```

#### Level 1: Pattern Memory & Reflex ✅ Implemented

Instinctive responses to exact input patterns, bypassing LLM.
- `ReflexManager` supports teaching and reflex triggering (`tryReflex`)
- Dynamic weight scaling + confidence threshold gating
- Example: "What's your name?" → instant "BEDO" response (no LLM)
- **Limitation:** "What's your name?" and "Tell me your name" are treated as different inputs

#### Level 2: Semantic Generalization ⬜ Next Breakthrough

Trigger the same reflex for semantically similar but differently worded inputs. Replace character-level encoding with LLM embeddings as the reflex perception layer.

```
Current:  "What's your name?" → char encoding → match reflex
Target:   "What's your name?" → Embedding → vector similarity → match reflex
          "Tell me your name" → Embedding  ↗
```

#### Level 3: Temporal Pattern Recognition ⬜

SNN's **absolute advantage** over traditional AI — LIF neurons natively encode time, STDP natively captures causal ordering.

| Scenario          | Temporal Pattern                                             | SNN Response             |
| ----------------- | ------------------------------------------------------------ | ------------------------ |
| Anomaly Detection | Login → Change password → Large transfer (within 5 min)      | 🚨 Risk alert             |
| Intent Prediction | Browse product → Add to cart → Check coupons                 | 💡 Proactive coupon       |
| Fault Prediction  | Temperature rising → Vibration anomaly → Current fluctuation | ⚠️ Predictive maintenance |

#### Level 4: Multimodal Perception Fusion ⬜

Simultaneously process multiple data sources (text, metrics, sensor streams) via `UniversalSensoryGateway` for real-time unified judgment. Applicable to multi-signal customer service, IoT industrial monitoring, etc.

#### Level 5: Autonomous Evolution & Knowledge Transfer ⬜

System autonomously discovers new knowledge and transfers learned capabilities across domains. Built upon `CuriosityModule`, `PriceEvolutionEngine`, `MirrorMechanism`, and `KnowledgeGraph`.

### Technical Bottlenecks

| Level | Bottleneck                                                    | Difficulty | Approach                                                             |
| ----- | ------------------------------------------------------------- | ---------- | -------------------------------------------------------------------- |
| L2    | Semantic generalization (different expressions, same meaning) | ⭐⭐⭐        | Introduce embedding vectors as reflex perception layer               |
| L3    | Long-term temporal memory                                     | ⭐⭐         | Extend `TemporalBuffer` window + hierarchical clocks                 |
| L3    | Catastrophic forgetting                                       | ⭐⭐⭐⭐       | `BrainRegion` spatial isolation + Elastic Weight Consolidation (EWC) |
| L4    | Multimodal alignment                                          | ⭐⭐⭐        | `UniversalSensoryGateway` normalization + cross-modal attention      |
| L5    | Knowledge transfer                                            | ⭐⭐⭐⭐⭐      | `KnowledgeGraph` causal similarity + cross-domain imitation          |

---

## Core Application Scenarios

### 1. Customer Service "Spinal Cord Layer"

```mermaid
graph LR
    A["User Message"] --> B{"SNN Reflex Decision"}
    B -->|"High confidence (>0.7)"| C["Direct reply<br/>Latency < 10ms"]
    B -->|"Medium confidence (0.3-0.7)"| D["SNN suggestion + LLM verification<br/>Latency ~1s"]
    B -->|"Low confidence (<0.3)"| E["Full LLM inference<br/>Latency ~3s"]
    C --> F["Dopamine Reinforcement"]
    D --> F
    E --> G["STDP Learning<br/>Aim for reflex next time"]
```

80% of customer service queries are repetitive. SNN reflexes can reduce latency from 3 seconds to 10 milliseconds, cutting LLM API costs by 80%.

### 2. Real-time Anomaly Detection

SNN's irreplaceable advantages: stream processing (no batching needed), temporal sensitivity (same events in different order carry different meaning), online learning (reflexes established within a few samples). Applicable to financial risk control, cybersecurity, industrial monitoring.

### 3. Personalized Recommendation

User browses A → STDP forms A→B synapse → next time user browses A, B is automatically activated. Real-time personalization at zero additional inference cost.

### 4. Adaptive Education

SNN tracks learning rhythm: correct answers (dopamine reward, difficulty reinforcement), wrong answers (lower difficulty, trigger review), long pauses (proactive hints). Each student develops a unique "difficulty curve" reflex arc.

### 5. Edge Computing / IoT

Trained SNN models can be exported as minimal weight files (`BrainPersistence` already supports this), running on embedded devices without network connectivity. Cloud LLM is only invoked when SNN cannot handle the reflex.

### 6. Game AI / NPC Behavior

SNN is naturally suited for modeling "NPCs with personality": curiosity (`CuriosityModule`), dynamic formation of fear/trust reflexes, same NPC developing different "personalities" for different players.

---

## BEDOShell Interactive CLI

BEDOShell is BEDO's primary interaction interface, supporting conversation, status monitoring, reward/punishment feedback, and autonomous learning triggers.

### Launch

```bash
mvn clean compile
java -cp target/classes:$(cat cp.txt) org.bedo.cli.BEDOShell
```

On startup, the system auto-initializes the cognitive core (SNN + LLM + Memory + Graph). If external services (Milvus/Neo4j/Gemini) are unavailable, it automatically falls back to offline SNN-only mode.

### Command Reference

Type text directly to chat with BEDO. Commands start with `/`:

| Command                | Shortcut | Description                                                                                 |
| ---------------------- | -------- | ------------------------------------------------------------------------------------------- |
| `/status`              | `/s`     | System overview (tick count, module status, cumulative rewards)                             |
| `/dashboard`           | `/d`     | Full health dashboard (modules + SNN regions + synapse stats + session stats)               |
| `/neuron`              | `/n`     | SNN neuron status (membrane potential and spikes for sensory/association/executive regions) |
| `/synapse`             | `/syn`   | Synapse weight distribution (avg/max/min weight, TOP 5 strongest synapses)                  |
| `/memory`              | `/m`     | Vector memory store status (entries, strength, positive/negative feedback counts)           |
| `/graph`               | `/g`     | Knowledge graph connection status                                                           |
| `/reward [n]`          | `/r`     | Reward last response (default +5, triggers STDP reinforcement + subconscious learning)      |
| `/punish [n]`          | `/p`     | Punish last response (default -5, triggers STDP weakening)                                  |
| `/learn A->B`          | `/l`     | Manually add knowledge relation (e.g., `/learn hunger->eating`)                             |
| `/explore`             | `/e`     | Trigger autonomous exploration (based on curiosity module topics)                           |
| `/consolidate [topic]` | `/c`     | Trigger memory consolidation (SNN replay, optionally specify topic)                         |
| `/clear`               | —        | Clear screen                                                                                |
| `/quit`                | `/q`     | Exit                                                                                        |

### Typical Workflow

```
BEDO> Hello, who are you?                # Direct conversation
【BEDO】I am BEDO, a cognitive system based on spiking neural networks...

BEDO> /r                                  # Good answer, give reward
>>> Reward +5.0 (triggering STDP reinforcement)

BEDO> /learn greeting->friendly           # Teach a knowledge relation
>>> Learned: greeting → friendly

BEDO> /d                                  # View system health dashboard
╔════════════════════════════════════════╗
║        BEDO 2.0 Health Dashboard       ║
╚════════════════════════════════════════╝
...

BEDO> /e                                  # Trigger autonomous exploration
>>> [Autonomous Exploration] Complete!

BEDO> /c greeting                         # Consolidate "greeting" related memories
>>> [Memory Consolidation] Complete! Consolidated 3 memories related to "greeting"
```

---

## Core Principles

### LIF Neuron Model (Leaky Integrate-and-Fire)
Simulates biological neuron electrophysiology: membrane potential accumulation and leakage, spike firing and refractory period, threshold triggering mechanism.

### STDP Learning Rule (Spike-Timing Dependent Plasticity)
Causal learning based on spike timing: pre-synaptic neuron fires before post-synaptic → strengthen connection (LTP); reverse order → weaken connection (LTD).

### Price Equation
Evolutionary survival-of-the-fittest mechanism for synapses:
```
Δz̄ = (1/w̄) * Cov(wᵢ, zᵢ) + (1/w̄) * E(wᵢ * Δzᵢ)
      ↑ Selection (survival of the fittest)  ↑ Transmission (random mutation)
```

### Energy Metabolism System
Generates survival pressure and evolutionary motivation: basal metabolic cost, spike cost calculation, energy crisis triggers mass synaptic pruning.

### Dopamine Modulation
Reward feedback consolidates learning outcomes: Eligibility Trace (temporary memory) → dopamine signal converts traces into permanent weight changes.

---

## Quick Start

### Requirements
- Java 8+
- Maven 3.6+

### Build
```bash
mvn clean compile
```

### Run Simulation
```bash
mvn exec:java -Dexec.mainClass="org.bedo.test.BEDOSimulationRunner"
```

### Run Training Interface
```bash
mvn exec:java -Dexec.mainClass="org.bedo.test.TrainerInterface"
```

## Usage Examples

### Create and Train a BEDO System

```java
// Parameters: sensory neurons, association neurons, executive neurons, evolution cycle
BEDOSystem system = new BEDOSystem(4, 6, 2, 50);

// Input signals
Map<Integer, Double> inputs = new HashMap<>();
inputs.put(1, 1.5);  // Neuron 1 receives current 1.5
inputs.put(2, 1.5);  // Neuron 2 receives current 1.5

// Run one tick
boolean triggered = system.tick(inputs);

// Give feedback
if (triggered) {
    system.reward(15.0);   // Correct behavior, reward
} else {
    system.punish(5.0);    // Wrong behavior, punish
}
```

### Save / Restore Brain State

```java
BrainPersistence persistence = new BrainPersistence("./brain_data");

// Save
persistence.saveWeights(system.getAllSynapses(), "my_brain");

// Restore
List<WeightRecord> records = persistence.loadWeights("my_brain");
persistence.applyWeights(system.getAllSynapses(), records);
```

## Tuning Guide

| Parameter           | Recommended Range | Description                       |
| ------------------- | ----------------- | --------------------------------- |
| Initial Energy      | 100-500           | Adjust based on training scale    |
| Basal Metabolism    | 0.001-0.05        | Lower values extend survival time |
| Spike Cost          | 0.1-1.0           | Controls activity frequency       |
| Selection Intensity | 0.05-0.2          | Evolution speed                   |
| Mutation Rate       | 0.01-0.05         | Exploration degree                |
| Pruning Threshold   | 0.03-0.1          | Synapse elimination criteria      |

## License

MIT License

## References

- Price, G. R. (1970). Selection and covariance. *Nature*.
- Gerstner, W., & Kistler, W. M. (2002). *Spiking neuron models*.
- Song, S., Miller, K. D., & Abbott, L. F. (2000). Competitive Hebbian learning through spike-timing-dependent synaptic plasticity.
