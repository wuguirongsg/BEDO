package org.bedo.engine;

import org.bedo.config.BEDOConfig;
import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.graph.*;
import org.bedo.llm.*;
import org.bedo.memory.*;
import org.bedo.reflex.*;

import java.util.*;

/**
 * 认知核心 - BEDO 2.0 的统一接口
 * 
 * 整合所有认知模块：
 * - BEDO SNN（神经决策核心）
 * - 向量记忆（海马体）
 * - 知识图谱（语义皮层）
 * - LLM 桥接（外脑顾问）
 */
public class CognitiveCore {

    // 核心组件
    private final BEDOSystem snn;
    private final BEDOConfig config;

    // 外部记忆
    private VectorStore vectorStore;
    private MemoryAugmentedGateway memoryGateway;
    private ConsolidationManager consolidationManager;
    private PruningManager pruningManager;

    // 知识图谱
    private KnowledgeGraph knowledgeGraph;
    private CausalReasoner causalReasoner;
    private LogicValidator logicValidator;

    // LLM 集成
    private GeminiClient geminiClient;
    private SemanticEncoder semanticEncoder;
    private OutputTranslator outputTranslator;
    private EntityExtractor entityExtractor;

    // 潜意识反射
    private ReflexManager reflexManager;
    private ReflexStorage reflexStorage;

    // 对话缓存
    private ConversationCache conversationCache;

    // 好奇心模块
    private CuriosityModule curiosityModule;

    // 记忆重播引擎（SNN 核心学习）
    private MemoryReplayEngine memoryReplayEngine;

    // 自主探索器（好奇心驱动学习）
    private AutonomousExplorer autonomousExplorer;

    // 状态
    private boolean initialized = false;
    private long tickCount = 0;
    private String lastContext = null;

    /**
     * 创建认知核心
     */
    public CognitiveCore() {
        this.config = BEDOConfig.getInstance();
        this.snn = new BEDOSystem();
    }

    /**
     * 使用自定义配置创建
     */
    public CognitiveCore(BEDOConfig config) {
        this.config = config;
        this.snn = new BEDOSystem();
    }

    /**
     * 初始化所有模块
     */
    public void initialize() throws Exception {
        System.out.println(">>> [认知核心] 初始化中...");

        // 加载环境变量配置
        config.loadFromEnvironment();
        config.printSummary();

        // 初始化向量记忆
        initializeMemory();

        // 初始化知识图谱
        initializeGraph();

        // 初始化 LLM
        initializeLLM();

        // 初始化好奇心模块
        // 初始化好奇心模块
        curiosityModule = new CuriosityModule(snn.getAssociationRegion());
        System.out.println(">>> [好奇心] 模块已启用");

        // 初始化反射系统
        initializeReflexSystem();

        initialized = true;
        System.out.println(">>> [认知核心] 初始化完成");
    }

    /**
     * 仅初始化 SNN（不需要外部服务）
     */
    public void initializeSNNOnly() {
        System.out.println(">>> [认知核心] 仅初始化 SNN（离线模式）");
        initialized = true;
    }

    private void initializeMemory() {
        try {
            vectorStore = new MilvusVectorStore(
                    config.getMilvusHost(),
                    config.getMilvusPort(),
                    config.getMilvusCollection(),
                    config.getVectorDimension());
            vectorStore.initialize();

            memoryGateway = new MemoryAugmentedGateway(vectorStore);
            memoryGateway.setRealityWeight(config.getMemoryRealityWeight());
            memoryGateway.setMemoryWeight(config.getMemoryRecallWeight());

            consolidationManager = new ConsolidationManager(vectorStore, snn, config.getVectorDimension());

            pruningManager = new PruningManager(vectorStore);
            pruningManager.setDecayRate(config.getMemoryDecayRate());
            pruningManager.setDeathThreshold(config.getMemoryDeathThreshold());

            System.out.println(">>> [海马体] 初始化成功");
        } catch (Exception e) {
            System.err.println(">>> [海马体] 初始化失败，回退到内存模式: " + e.getMessage());
            // 回退：不使用向量记忆
            vectorStore = null;
            memoryGateway = null;
        }
    }

    private void initializeGraph() {
        try {
            knowledgeGraph = new Neo4jKnowledgeGraph(
                    config.getNeo4jUri(),
                    config.getNeo4jUsername(),
                    config.getNeo4jPassword());
            knowledgeGraph.initialize();

            causalReasoner = new CausalReasoner(knowledgeGraph);
            causalReasoner.setMaxSearchDepth(config.getMaxCausalSearchDepth());

            logicValidator = new LogicValidator(knowledgeGraph);
            logicValidator.setValidationThreshold(config.getActionValidationThreshold());

            System.out.println(">>> [语义皮层] 初始化成功");
        } catch (Exception e) {
            System.err.println(">>> [语义皮层] 初始化失败，回退到无图谱模式: " + e.getMessage());
            knowledgeGraph = null;
            causalReasoner = null;
            logicValidator = null;
        }
    }

    private void initializeLLM() {
        String apiKey = config.getGeminiApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            System.err.println(">>> [外脑] 未配置 Gemini API Key，LLM 功能禁用");
            return;
        }

        geminiClient = new GeminiClient(apiKey);
        semanticEncoder = new SemanticEncoder(geminiClient);
        outputTranslator = new OutputTranslator(geminiClient);
        entityExtractor = new EntityExtractor(geminiClient);

        // 初始化对话缓存
        conversationCache = new ConversationCache(100, 3600_000);
        outputTranslator.setConversationCache(conversationCache);

        // 配置记忆固化管理器
        if (consolidationManager != null) {
            consolidationManager.setConversationCache(conversationCache);
            consolidationManager.setEntityExtractor(entityExtractor);
            consolidationManager.setSemanticEncoder(semanticEncoder); // 用于长期记忆存储
            if (knowledgeGraph != null) {
                consolidationManager.setKnowledgeGraph(knowledgeGraph);
            }
        }

        // 配置输出翻译器的长期记忆检索
        if (vectorStore != null && semanticEncoder != null) {
            outputTranslator.setVectorStore(vectorStore);
            outputTranslator.setSemanticEncoder(semanticEncoder);
        }

        // 初始化记忆重播引擎
        if (vectorStore != null && semanticEncoder != null) {
            memoryReplayEngine = new MemoryReplayEngine(snn, vectorStore, semanticEncoder);
            System.out.println(">>> [记忆重播] 引擎已启用");
        }

        // 初始化自主探索器
        if (vectorStore != null && semanticEncoder != null) {
            autonomousExplorer = new AutonomousExplorer(
                    geminiClient, semanticEncoder, memoryReplayEngine,
                    vectorStore, entityExtractor, knowledgeGraph);
            System.out.println(">>> [自主探索] 引擎已启用");
        }

        System.out.println(">>> [外脑] 初始化成功");
    }

    private void initializeReflexSystem() {
        // 创建反射存储 (复用现有的图谱和向量库)
        if (knowledgeGraph instanceof Neo4jKnowledgeGraph) {
            if (vectorStore instanceof MilvusVectorStore) {
                reflexStorage = new ReflexStorage((Neo4jKnowledgeGraph) knowledgeGraph,
                        (MilvusVectorStore) vectorStore);
            } else {
                reflexStorage = new ReflexStorage((Neo4jKnowledgeGraph) knowledgeGraph);
            }
            reflexStorage.initialize();
        }

        // 创建反射管理器
        if (reflexStorage != null) {
            reflexManager = new ReflexManager(reflexStorage);
        } else {
            reflexManager = new ReflexManager(snn.getSensoryRegion());
        }

        System.out.println(">>> [潜意识] 反射系统已就绪 (" + (reflexStorage != null ? "混合存储" : "内存模式") + ")");
    }

    // ============ 核心处理流程 ============

    /**
     * 处理文本输入（完整认知流程）
     * 
     * @param textInput 用户输入文本
     * @return 自然语言响应
     */
    public String processText(String textInput) throws Exception {
        if (!initialized) {
            throw new IllegalStateException("认知核心未初始化");
        }

        System.out.println("\n>>> [认知] 处理输入: " + textInput);

        // 0. 潜意识反射 (System 1)
        // 尝试快速 SNN 反射 (无需 Embedding)
        if (reflexManager != null) {
            ReflexResult reflex = reflexManager.tryReflex(textInput, snn.getCurrentTick());
            if (reflex.isConfident()) {
                String output = reflex.getOutput();
                System.out.println(">>> [潜意识] ⚡️ 快速响应: " + output + " (置信度: "
                        + String.format("%.2f", reflex.getConfidence()) + ")");
                return output;
            }
        }

        // 1. 语义编码：文本 -> 神经电流
        Map<Integer, Double> sensoryCurrents = encodeInput(textInput);

        // 0.5 潜意识语义反射 (System 1.5)
        // 如果有了 Embedding，尝试语义匹配
        if (reflexManager != null && semanticEncoder != null) {
            try {
                // 这里我们假设 encodeInput 内部已经生成并缓存了 embedding，但为了安全重新获取或优化
                // 暂时直接调用 getEmbedding (有缓存)
                float[] embedding = semanticEncoder.getEmbedding(textInput);
                ReflexResult reflex = reflexManager.tryReflex(textInput, snn.getCurrentTick(), embedding);
                if (reflex.isConfident()) {
                    String output = reflex.getOutput();
                    System.out.println(">>> [潜意识] ⚡️ 语义响应: " + output + " (置信度: "
                            + String.format("%.2f", reflex.getConfidence()) + ")");
                    return output;
                }
            } catch (Exception ignored) {
                // 忽略 embedding 获取失败，继续正常流程
            }
        }

        // 2. 记忆增强：融合经验回忆
        Map<Integer, Double> augmentedCurrents = augmentWithMemory(sensoryCurrents, textInput);

        // 3. SNN 处理：神经决策
        Set<Integer> executiveOutput = processSNN(augmentedCurrents);

        // 4. 逻辑校验：检查输出合理性
        executiveOutput = validateOutput(textInput, executiveOutput);

        // 5. 输出翻译：脉冲 -> 自然语言
        String response = translateOutput(executiveOutput, textInput);

        // 6. 保存到对话缓存
        if (conversationCache != null) {
            conversationCache.addUserMessage(textInput);
            conversationCache.addAssistantMessage(response);
        }

        // 7. 好奇心驱动：计算内在奖励
        if (curiosityModule != null) {
            double intrinsicReward = curiosityModule.processPattern(executiveOutput, textInput);
            // 记录当前话题（高好奇心话题会自动加入探索队列）
            curiosityModule.setCurrentTopic(textInput);
            if (intrinsicReward > 0.5) {
                System.out.println(">>> [好奇心] " + curiosityModule.getStatusSummary());
                // 自动强化学习
                snn.reward(intrinsicReward);

                // 自动探索触发器 (已按需禁用)
                // 条件：好奇心水平 > 0.6 且 距离上次探索超过 10 秒
                /*
                 * if (curiosityModule.getCuriosityLevel() > 0.6 && autonomousExplorer != null)
                 * {
                 * long timeSinceLast = System.currentTimeMillis() -
                 * autonomousExplorer.getLastExplorationTime();
                 * if (timeSinceLast > 10_000) {
                 * System.out.println(">>> [自动探索] 好奇心爆棚！开始主动研究话题: " + textInput);
                 * // 异步执行探索避免阻塞对话
                 * new Thread(() -> {
                 * autonomousExplorer.explore(textInput);
                 * }).start();
                 * }
                 * }
                 */
            }
        }
        lastContext = textInput;

        // 8. 记忆固化：记录成功经验
        postProcess(textInput, response);

        return response;
    }

    /**
     * 处理原始神经输入
     */
    public Set<Integer> processRaw(Map<Integer, Double> inputs) {
        snn.tick(inputs);
        tickCount++;
        return getExecutiveOutput();
    }

    /**
     * 获取执行层活跃神经元索引
     */
    private Set<Integer> getExecutiveOutput() {
        Set<Integer> activeNeurons = new HashSet<>();
        BrainRegion executive = snn.getExecutiveRegion();
        if (executive != null) {
            for (int i = 0; i < executive.getNeuronCount(); i++) {
                Neuron neuron = executive.getNeuron(i);
                // 检查神经元最近是否发放
                if (neuron != null && neuron.getLastSpikeTime() == snn.getCurrentTick()) {
                    activeNeurons.add(i);
                }
            }
        }
        return activeNeurons;
    }

    /**
     * 步骤1：语义编码
     */
    private Map<Integer, Double> encodeInput(String text) throws Exception {
        if (semanticEncoder != null) {
            return semanticEncoder.encode(text);
        }
        // 回退：简单字符编码
        return simpleEncode(text);
    }

    private Map<Integer, Double> simpleEncode(String text) {
        Map<Integer, Double> currents = new HashMap<>();
        for (int i = 0; i < text.length(); i++) {
            int neuronIndex = text.charAt(i) % 64;
            currents.merge(neuronIndex, 1.0, Double::sum);
        }
        return currents;
    }

    /**
     * 步骤2：记忆增强
     */
    private Map<Integer, Double> augmentWithMemory(Map<Integer, Double> currents, String text) {
        if (memoryGateway == null || semanticEncoder == null) {
            return currents;
        }

        try {
            float[] embedding = semanticEncoder.getEmbedding(text);
            return memoryGateway.processInput(currents, embedding);
        } catch (Exception e) {
            System.err.println(">>> [记忆召回] 失败: " + e.getMessage());
            return currents;
        }
    }

    /**
     * 步骤3：SNN 处理
     */
    private Set<Integer> processSNN(Map<Integer, Double> inputs) {
        Set<Integer> cumulativeOutput = new HashSet<>();

        System.out.println(">>> [DEBUG] SNN Processing Start (5 ticks)");
        // 多步处理以允许内部联想 (增加到 5 步以确保信号传播)
        for (int i = 0; i < 5; i++) {
            if (i == 0) {
                snn.tick(inputs);
            } else {
                snn.tick(new HashMap<>()); // 自由运行
            }
            tickCount++;

            // 调试日志
            System.out.printf("    Tick %d | S: %d | A: %d | E: %d%n",
                    i + 1,
                    snn.getSensoryRegion().getLastTickSpikeCount(),
                    snn.getAssociationRegion().getLastTickSpikeCount(),
                    snn.getExecutiveRegion().getLastTickSpikeCount());

            // 累积每一步的输出
            cumulativeOutput.addAll(getExecutiveOutput());
        }
        System.out.println(">>> [DEBUG] Cumulative Executive Output Size: " + cumulativeOutput.size());
        return cumulativeOutput;
    }

    /**
     * 步骤4：逻辑校验
     */
    private Set<Integer> validateOutput(String context, Set<Integer> output) {
        if (logicValidator == null || output.isEmpty()) {
            return output;
        }

        // 将输出模式转换为动作名称进行校验
        // 这里简化处理，实际应有更复杂的映射
        return output;
    }

    /**
     * 步骤5：输出翻译
     */
    private String translateOutput(Set<Integer> output, String context) throws Exception {
        if (outputTranslator != null) {
            return outputTranslator.translate(output, context);
        }
        // 回退：简单描述
        return "我已处理您的请求。神经活动模式: " + output;
    }

    /**
     * 步骤6：后处理
     */
    private void postProcess(String input, String response) {
        // 定期记忆维护
        if (tickCount % 100 == 0 && pruningManager != null) {
            pruningManager.performMaintenance();
        }
    }

    // ============ 奖惩反馈 ============

    /**
     * 给予奖励
     */
    public void reward(double amount) {
        snn.reward(amount);

        // 触发记忆固化检查
        if (consolidationManager != null) {
            consolidationManager.checkAndConsolidate(amount, null);
        }
    }

    /**
     * 给予惩罚
     */
    public void punish(double amount) {
        snn.punish(amount);

        // 调整记忆权重（惊奇度）
        if (memoryGateway != null) {
            double surprise = memoryGateway.calculateSurprise(-amount);
            if (surprise > 0.5) {
                System.out.println(">>> [反思] 高惊奇度触发，切换到学习模式");
            }
        }
    }

    // ============ 知识管理 ============

    /**
     * 添加知识到图谱
     */
    public void addKnowledge(String fromConcept, String toConcept, String relation) throws Exception {
        if (knowledgeGraph == null) {
            throw new IllegalStateException("知识图谱未初始化");
        }

        knowledgeGraph.upsertNode(GraphNode.LABEL_CONCEPT, fromConcept, null);
        knowledgeGraph.upsertNode(GraphNode.LABEL_CONCEPT, toConcept, null);
        knowledgeGraph.createRelation(
                GraphNode.LABEL_CONCEPT, fromConcept,
                GraphNode.LABEL_CONCEPT, toConcept,
                relation, null);

        System.out.println(">>> [知识] 添加: " + fromConcept + " -[" + relation + "]-> " + toConcept);
    }

    /**
     * 查询因果关系
     */
    public String queryCausality(String from, String to) throws Exception {
        if (causalReasoner == null) {
            return "因果推理未启用";
        }

        double strength = causalReasoner.evaluateCausalStrength(from, to);
        return String.format("%s 到 %s 的因果强度: %.2f", from, to, strength);
    }

    // ============ 状态查询 ============

    public boolean isInitialized() {
        return initialized;
    }

    public long getTickCount() {
        return tickCount;
    }

    public BEDOSystem getSNN() {
        return snn;
    }

    public BEDOConfig getConfig() {
        return config;
    }

    public boolean hasMemory() {
        return vectorStore != null;
    }

    public boolean hasGraph() {
        return knowledgeGraph != null;
    }

    public boolean hasLLM() {
        return geminiClient != null;
    }

    public CuriosityModule getCuriosityModule() {
        return curiosityModule;
    }

    public String getCuriosityStatus() {
        if (curiosityModule != null) {
            return curiosityModule.getStatusSummary();
        }
        return "未启用";
    }

    // ============ 自主学习 ============

    /**
     * 执行自主探索学习
     * 选择好奇心最高的话题进行探索
     * 
     * @return 是否成功探索
     */
    public boolean exploreAutonomously() {
        if (curiosityModule == null || autonomousExplorer == null) {
            return false;
        }

        // 获取好奇心最高的话题
        String topic = curiosityModule.getTopExplorationTopic();
        if (topic == null) {
            System.out.println(">>> [自主探索] 暂无待探索话题");
            return false;
        }

        // 执行探索
        boolean success = autonomousExplorer.explore(topic);

        // 探索完成后移除话题
        if (success) {
            curiosityModule.removeExplorationTopic(topic);
            curiosityModule.markAsExplored(topic);
        }

        return success;
    }

    /**
     * 强化最近一次交互（形成反射）
     * 
     * @param input    最近的输入
     * @param output   最近的输出
     * @param strength 强化强度
     */
    public void reinforceInteraction(String input, String output, double strength) {
        if (reflexManager != null) {
            reflexManager.reinforce(input, output, strength);
        }
    }

    /**
     * 记忆巩固
     */
    public int consolidateMemories(String topic) {
        if (consolidationManager == null) {
            return 0;
        }

        if (topic != null) {
            return consolidationManager.consolidateByTopic(topic);
        } else {
            return consolidationManager.runConsolidationCycle();
        }
    }

    /**
     * 获取自主学习状态摘要
     */
    public String getAutonomousLearningStatus() {
        StringBuilder sb = new StringBuilder();

        if (memoryReplayEngine != null) {
            sb.append(memoryReplayEngine.getStatusSummary());
        }

        if (autonomousExplorer != null) {
            if (sb.length() > 0)
                sb.append(" | ");
            sb.append(autonomousExplorer.getStatusSummary());
        }

        if (curiosityModule != null && curiosityModule.hasExplorationTopics()) {
            if (sb.length() > 0)
                sb.append(" | ");
            sb.append("待探索: ").append(curiosityModule.getExplorationTopics().size()).append("个");
        }

        return sb.length() > 0 ? sb.toString() : "未启用";
    }

    /**
     * 获取记忆重播引擎
     */
    public MemoryReplayEngine getMemoryReplayEngine() {
        return memoryReplayEngine;
    }

    /**
     * 获取自主探索器
     */
    public AutonomousExplorer getAutonomousExplorer() {
        return autonomousExplorer;
    }

    /**
     * 关闭所有连接
     */
    public void shutdown() {
        System.out.println(">>> [认知核心] 关闭中...");

        if (vectorStore != null) {
            vectorStore.close();
        }
        if (knowledgeGraph != null) {
            knowledgeGraph.close();
        }
        if (geminiClient != null) {
            geminiClient.close();
        }

        System.out.println(">>> [认知核心] 已关闭");
    }
}
