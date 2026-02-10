# BEDO — Bio-Evolutionary Digital Organism

**生物进化数字有机体** — 将脉冲神经网络（SNN）与大语言模型（LLM）融合的认知 AI 系统。

[English](README.md)

BEDO 不是传统的 AI 算法，而是一个**具有代谢压力、进化动力和层级认知的数字生态系统**。它模拟生物大脑的多种机制（神经元、突触、多巴胺、进化选择、条件反射），实现持续自主学习与进化。

> **核心理念：不是用 SNN 替代 LLM，而是用 SNN 接管 LLM 90% 的重复工作量。**

---

## 系统架构现状

共 **52 个 Java 文件**，分布在 **10 个包** 中，约 **12,000+ 行代码**。

```mermaid
graph TD
    CLI["cli<br/>BEDOShell"] --> ENGINE["engine<br/>11 个类"]
    ENGINE --> CORE["core<br/>5 个类"]
    ENGINE --> GATEWAY["gateway<br/>2 个类"]
    ENGINE --> LLM["llm<br/>4 个类"]
    ENGINE --> MEMORY["memory<br/>7 个类"]
    ENGINE --> BRIDGE["bridge<br/>2 个类"]
    ENGINE --> REFLEX["reflex<br/>4 个类"]
    ENGINE --> GRAPH["graph<br/>6 个类"]
    ENGINE --> PERSIST["persistence<br/>1 个类"]
    ENGINE --> CONFIG["config<br/>1 个类"]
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

### 包职责一览

| 包名          | 核心类                                                                                      | 职责                                       |
| ------------- | ------------------------------------------------------------------------------------------- | ------------------------------------------ |
| `core`        | `Neuron`、`Synapse`、`BrainRegion`、`RawSensoryEncoder`、`SequenceMemory`、`TemporalBuffer` | SNN 基础组件（LIF 模型、STDP、突触可塑性） |
| `engine`      | `CognitiveCore`、`BEDOSystem`、`DopamineModulator`、`PriceEvolutionEngine` 等 11 个类       | 认知编排、学习机制、进化引擎               |
| `gateway`     | `SemanticEncoder`、`UniversalSensoryGateway`                                                | 输入编码（关键词/情感 → 神经电流）         |
| `llm`         | `GeminiClient`、`SemanticEncoder`、`OutputTranslator`、`EntityExtractor`                    | LLM API、Embedding、输出翻译               |
| `memory`      | `VectorStore`、`MilvusVectorStore`、`ConsolidationManager` 等 7 个类                        | 向量记忆存储与巩固                         |
| `bridge`      | `BridgeProtocol`、`LimbicSystem`                                                            | SNN ↔ LLM 桥接、情绪状态                   |
| `reflex`      | `ReflexManager`、`ReflexOutputNeuron`、`ReflexResult`、`ReflexStorage`                      | 快速反射通路                               |
| `graph`       | `KnowledgeGraph`、`Neo4jKnowledgeGraph`、`CausalReasoner` 等 6 个类                         | 知识图谱与因果推理                         |
| `persistence` | `BrainPersistence`                                                                          | 突触权重序列化持久化                       |
| `config`      | `BEDOConfig`                                                                                | 中心化配置（单例模式）                     |
| `cli`         | `BEDOShell`                                                                                 | 交互式命令行界面                           |

### 数据流

```mermaid
sequenceDiagram
    participant User as 用户
    participant Shell as BEDOShell
    participant Core as CognitiveCore
    participant Reflex as ReflexManager
    participant Encoder as SemanticEncoder
    participant SNN as BEDOSystem
    participant Bridge as BridgeProtocol
    participant LLM as GeminiClient
    participant Memory as VectorStore
    participant Graph as KnowledgeGraph

    User->>Shell: 输入文本
    Shell->>Core: processText(input)
    Core->>Reflex: tryReflex(input)
    alt 反射触发（高置信度）
        Reflex-->>Core: ReflexResult（直接响应）
    else 反射未触发
        Core->>Encoder: encode(input) → 神经元电流
        Core->>SNN: tick(currents) → 脉冲模式
        Core->>Bridge: process(context, uncertainty)
        Bridge->>LLM: analyze(context)
        LLM-->>Bridge: LLM 响应
        Core->>Memory: 存储/检索记忆
        Core->>Graph: 存储知识关系
    end
    Core-->>Shell: 响应文本
    Shell-->>User: 显示响应
```

### 架构优势

| 方面             | 详情                                                                   |
| ---------------- | ---------------------------------------------------------------------- |
| **仿生设计**     | 忠实建模 LIF 神经元、STDP、多巴胺/奖励信号和进化选择                   |
| **多学习范式**   | 赫布学习、STDP、多巴胺强化、普莱斯方程进化、巴甫洛夫条件反射、模仿学习 |
| **外部存储抽象** | `VectorStore` 和 `KnowledgeGraph` 使用清晰的接口+实现模式              |
| **SNN-LLM 分离** | 桥接协议决定何时从"本能" SNN 升级到"理性" LLM                          |
| **反射系统**     | 高置信度时直接绕过 LLM — 降低延迟和 API 成本                           |
| **持久化**       | `BrainPersistence` 实现跨会话学习连续性                                |

---

## 已知架构问题

### 🔴 严重问题

**`CognitiveCore` 上帝类（God Class）** — 694 行、约 38 个方法，直接引用 10+ 个子系统。任何子系统都无法独立测试、扩展或修改。\
→ **建议：** 拆分为管线阶段（`InputPipeline`、`ProcessingPipeline`、`OutputPipeline`），或使用事件总线模式解耦。

**重复的 `SemanticEncoder` 类** — `gateway.SemanticEncoder`（关键词/情感 → 特征，静态方法）与 `llm.SemanticEncoder`（文本 → Embedding，通过 Gemini API）功能完全不同却同名。\
→ **建议：** 重命名 `gateway.SemanticEncoder` 为 `KeywordFeatureEncoder`，并定义通用 `Encoder` 接口。

### 🟡 需关注

- **`engine` 包过载** — 11 个类混合了编排器、学习引擎、探索模块等不同职责。应拆分为 `learning`、`exploration` 子包。
- **关键抽象缺少接口** — `LLMClient`、`Encoder`、`ReflexEngine`、`EvolutionEngine` 均为具体类，缺乏接口抽象，无法替换或单独测试。
- **紧耦合与循环引用** — `LimbicSystem` ↔ `BEDOSystem` 互相引用；`OutputTranslator` 跨多包 setter 依赖；`MemoryReplayEngine` 跨 `engine` → `llm` → `memory` 引用。

### 🟢 轻微

- **硬编码调试语句** — 生产代码中散落 `System.out.println`，建议替换为 SLF4J 日志。
- **线程安全** — `BEDOConfig` 单例无同步机制；`Neuron` 和 `Synapse` 为可变对象无同步。

### 重构优先级

| 优先级 | 问题                         | 工作量 | 影响             |
| ------ | ---------------------------- | ------ | ---------------- |
| **P0** | 拆解 `CognitiveCore` 上帝类  | 高     | 解锁所有后续开发 |
| **P0** | 解决重复的 `SemanticEncoder` | 低     | 消除命名混淆     |
| **P1** | 定义 `LLMClient` 接口        | 中     | 支持模型切换     |
| **P1** | 拆分 `engine` 包为子包       | 低     | 提升可读性       |
| **P2** | `System.out.println` → SLF4J | 低     | 更好的可观测性   |
| **P2** | `BEDOConfig` 线程安全        | 低     | 防止竞态条件     |
| **P3** | 打破循环引用                 | 中     | 更清晰的依赖关系 |

---

## SNN 能力演进路线

### SNN vs LLM 定位

| 维度         | SNN（脉冲神经网络）              | LLM（大语言模型）            |
| ------------ | -------------------------------- | ---------------------------- |
| **计算范式** | 事件驱动（有脉冲才计算）         | 矩阵运算（每次全量推理）     |
| **核心优势** | 时序模式识别、在线学习、超低能耗 | 语义理解、逻辑推理、知识广度 |
| **响应速度** | 微秒级（突触直连）               | 秒级（API 调用）             |
| **学习方式** | 持续学习（STDP/多巴胺/进化）     | 预训练 + 微调（离线）        |
| **适合场景** | 高频、重复、低延迟、流式数据     | 低频、复杂、需要推理的任务   |

### 能力等级

```mermaid
graph LR
    L1["L1: 精确反射<br/>✅ 已实现"] --> L2["L2: 语义泛化反射<br/>🎯 最高 ROI"]
    L2 --> L3["L3: 时序模式识别<br/>杀手级能力"]
    L3 --> L4["L4: 多模态融合<br/>IoT/工业落地"]
    L4 --> L5["L5: 自主进化<br/>终极形态"]

    style L1 fill:#4CAF50
    style L2 fill:#FF9800
    style L3 fill:#2196F3
    style L4 fill:#9C27B0
    style L5 fill:#E91E63
```

#### Level 1：模式记忆与反射 ✅ 已实现

对精确匹配的输入模式做出直觉反应，绕过 LLM。
- `ReflexManager` 支持教学（teach）和反射触发（tryReflex）
- 动态权重缩放 + 置信度阈值门控
- 典型场景："你叫什么？" → 直接回答 "BEDO"（不经 LLM）
- **局限：** "你叫什么" 和 "你的名字是" 被视为不同输入

#### Level 2：语义泛化反射 ⬜ 下一步突破点

对语义相似但表达不同的输入触发相同反射。用 LLM Embedding 替代字符级编码作为反射感知层。

```
当前:  "你叫什么" → 字符编码 → 匹配反射
目标:  "你叫什么" → Embedding → 向量相似度 → 匹配反射
       "你的名字是" → Embedding ↗
```

#### Level 3：时序模式识别 ⬜

SNN 相对于传统 AI 的**绝对优势区** — LIF 神经元天然编码时间，STDP 天然捕捉因果顺序。

| 场景     | 时序模式                            | SNN 反应     |
| -------- | ----------------------------------- | ------------ |
| 异常检测 | 登录 → 改密码 → 大额转账（5分钟内） | 🚨 风险告警   |
| 意图预测 | 浏览商品 → 加购物车 → 查优惠券      | 💡 主动推券   |
| 故障预警 | 温度上升 → 振动异常 → 电流波动      | ⚠️ 预测性维护 |

#### Level 4：多模态感知融合 ⬜

同时处理多种数据源（文字、数值、传感器流），通过 `UniversalSensoryGateway` 实时融合出统一判断。适用于智能客服多信号融合、IoT 工业监控等场景。

#### Level 5：自主进化与知识迁移 ⬜

系统自主发现新知识，将一个领域学到的能力迁移到新领域。依赖 `CuriosityModule`、`PriceEvolutionEngine`、`MirrorMechanism` 和 `KnowledgeGraph`。

### 技术瓶颈

| 级别 | 瓶颈                         | 难度  | 攻克路径                                        |
| ---- | ---------------------------- | ----- | ----------------------------------------------- |
| L2   | 语义泛化（不同表达同一意思） | ⭐⭐⭐   | 引入 Embedding 向量作为反射感知层               |
| L3   | 长时序记忆                   | ⭐⭐    | 扩展 `TemporalBuffer` 窗口 + 分层时钟           |
| L3   | 灾难性遗忘                   | ⭐⭐⭐⭐  | `BrainRegion` 空间隔离 + 弹性权重巩固（EWC）    |
| L4   | 多模态对齐                   | ⭐⭐⭐   | `UniversalSensoryGateway` 归一化 + 跨模态注意力 |
| L5   | 知识迁移                     | ⭐⭐⭐⭐⭐ | `KnowledgeGraph` 因果相似度 + 跨域模仿          |

---

## 核心应用场景

### 1. 智能客服的"脊髓层"

```mermaid
graph LR
    A["用户消息"] --> B{"SNN 反射判断"}
    B -->|"高置信度 (>0.7)"| C["直接回复<br/>延迟 < 10ms"]
    B -->|"中置信度 (0.3-0.7)"| D["SNN 建议 + LLM 校验<br/>延迟 ~1s"]
    B -->|"低置信度 (<0.3)"| E["LLM 全量推理<br/>延迟 ~3s"]
    C --> F["多巴胺强化"]
    D --> F
    E --> G["STDP 学习<br/>下次争取反射处理"]
```

80% 的客服问题是重复的。SNN 反射可将延迟从 3 秒降到 10 毫秒，LLM API 成本下降 80%。

### 2. 实时异常检测

SNN 的不可替代优势：流式处理（无需攒批）、时序敏感（同事件不同顺序含义不同）、在线学习（几个样本即可建立反射）。适用于金融风控、网络安全、工业监控。

### 3. 个性化推荐

用户浏览 A → STDP 形成 A→B 突触 → 下次浏览 A 时自动激活 B。实时个性化，零额外推理成本。

### 4. 自适应教育

SNN 追踪学习节奏：正确答题（多巴胺奖励、难度加固）、错误答题（降低难度、触发回顾）、长时间停顿（主动提供提示）。每个学生拥有独特的"难度曲线"反射弧。

### 5. 边缘计算 / IoT

训练完成后的 SNN 模型可导出为极小的权重文件（`BrainPersistence` 已支持），运行在嵌入式设备上无需网络连接。仅在 SNN 无法反射时唤醒云端 LLM。

### 6. 游戏 AI / NPC 行为

SNN 天然适合建模"有性格的 NPC"：好奇（`CuriosityModule`）、恐惧/信任反射的动态形成、同一 NPC 对不同玩家产生不同"性格"。

---

## BEDOShell 交互式命令行

BEDOShell 是 BEDO 的主交互入口，支持对话、状态监控、奖惩反馈和自主学习触发。

### 启动

```bash
mvn clean compile
java -cp target/classes:$(cat cp.txt) org.bedo.cli.BEDOShell
```

启动后系统会自动初始化认知核心（SNN + LLM + 记忆 + 图谱）。如果外部服务（Milvus/Neo4j/Gemini）不可用，会自动降级为离线 SNN 模式。

### 命令参考

直接输入文字即可与 BEDO 对话，命令以 `/` 开头：

| 命令                   | 缩写   | 说明                                                       |
| ---------------------- | ------ | ---------------------------------------------------------- |
| `/status`              | `/s`   | 系统概览（Tick 数、模块在线状态、累计奖惩）                |
| `/dashboard`           | `/d`   | 完整健康面板（模块状态 + SNN 脑区 + 突触统计 + 会话统计）  |
| `/neuron`              | `/n`   | SNN 神经元状态（感知区/联想区/决策区的膜电位和脉冲）       |
| `/synapse`             | `/syn` | 突触权重分布（平均/最大/最小权重，TOP 5 最强突触）         |
| `/memory`              | `/m`   | 向量记忆库状态（记忆条目、强度、正负反馈计数）             |
| `/graph`               | `/g`   | 知识图谱连接状态                                           |
| `/reward [n]`          | `/r`   | 奖励上一轮回答（默认 +5，触发 STDP 强化 + 潜意识强化学习） |
| `/punish [n]`          | `/p`   | 惩罚上一轮回答（默认 -5，触发 STDP 削弱）                  |
| `/learn A->B`          | `/l`   | 手动添加知识关系（例：`/learn 饥饿->进食`）                |
| `/explore`             | `/e`   | 触发自主探索（基于好奇心模块的待探索话题）                 |
| `/consolidate [topic]` | `/c`   | 触发记忆巩固（SNN 重播，可指定主题）                       |
| `/clear`               | —      | 清屏                                                       |
| `/quit`                | `/q`   | 退出                                                       |

### 典型工作流

```
BEDO> 你好，你是谁？                    # 直接对话
【BEDO】我是 BEDO，一个基于脉冲神经网络的认知系统...

BEDO> /r                                # 回答不错，给予奖励
>>> 奖励 +5.0 (触发 STDP 强化)

BEDO> /learn 问候->友好                  # 教它知识关系
>>> 已学习: 问候 → 友好

BEDO> /d                                # 查看系统健康面板
╔════════════════════════════════════════╗
║          BEDO 2.0 健康面板             ║
╚════════════════════════════════════════╝
...

BEDO> /e                                # 触发自主探索
>>> [自主探索] 完成！

BEDO> /c 问候                            # 巩固"问候"相关记忆
>>> [记忆巩固] 完成！巩固了 3 条与 "问候" 相关的记忆
```

---

## 核心原理

### LIF 神经元模型 (Leaky Integrate-and-Fire)
模拟生物神经元的电生理特性：膜电位积聚与泄漏、脉冲发放与不应期、阈值触发机制。

### STDP 学习规则 (Spike-Timing Dependent Plasticity)
基于脉冲时间的因果学习：前神经元先于后神经元放电 → 增强连接 (LTP)；反之 → 削弱连接 (LTD)。

### 普莱斯方程 (Price Equation)
突触的优胜劣汰进化机制：
```
Δz̄ = (1/w̄) * Cov(wᵢ, zᵢ) + (1/w̄) * E(wᵢ * Δzᵢ)
      ↑ 选择项(优胜劣汰)      ↑ 传递项(随机变异)
```

### 能量代谢系统
产生生存压力和进化动机：基础代谢消耗、脉冲成本计算、能量危机触发大规模突触淘汰。

### 多巴胺调节
奖励反馈固化学习成果：资格迹 (Eligibility Trace) 临时记忆 → 多巴胺信号转化为永久权重变化。

---

## 快速开始

### 环境要求
- Java 8+
- Maven 3.6+

### 编译项目
```bash
mvn clean compile
```

### 运行仿真实验
```bash
mvn exec:java -Dexec.mainClass="org.bedo.test.BEDOSimulationRunner"
```

### 运行训练接口
```bash
mvn exec:java -Dexec.mainClass="org.bedo.test.TrainerInterface"
```

## 使用示例

### 创建并训练 BEDO 系统

```java
// 参数: 感知神经元数, 关联神经元数, 决策神经元数, 进化周期
BEDOSystem system = new BEDOSystem(4, 6, 2, 50);

// 输入信号
Map<Integer, Double> inputs = new HashMap<>();
inputs.put(1, 1.5);  // 神经元1 接收电流 1.5
inputs.put(2, 1.5);  // 神经元2 接收电流 1.5

// 运行一个 tick
boolean triggered = system.tick(inputs);

// 给予反馈
if (triggered) {
    system.reward(15.0);   // 正确行为，给予奖励
} else {
    system.punish(5.0);    // 错误行为，给予惩罚
}
```

### 保存/恢复脑状态

```java
BrainPersistence persistence = new BrainPersistence("./brain_data");

// 保存
persistence.saveWeights(system.getAllSynapses(), "my_brain");

// 恢复
List<WeightRecord> records = persistence.loadWeights("my_brain");
persistence.applyWeights(system.getAllSynapses(), records);
```

## 参数调优建议

| 参数     | 建议值     | 说明             |
| -------- | ---------- | ---------------- |
| 初始能量 | 100-500    | 根据训练规模调整 |
| 基础代谢 | 0.001-0.05 | 低值延长存活时间 |
| 脉冲成本 | 0.1-1.0    | 控制活动频率     |
| 选择强度 | 0.05-0.2   | 进化速度         |
| 变异率   | 0.01-0.05  | 探索程度         |
| 修剪阈值 | 0.03-0.1   | 突触淘汰标准     |

## 许可证

MIT License

## 参考文献

- Price, G. R. (1970). Selection and covariance. *Nature*.
- Gerstner, W., & Kistler, W. M. (2002). *Spiking neuron models*.
- Song, S., Miller, K. D., & Abbott, L. F. (2000). Competitive Hebbian learning through spike-timing-dependent synaptic plasticity.
