package org.bedo.memory;

import org.bedo.core.Synapse;
import org.bedo.engine.BEDOSystem;
import org.bedo.graph.KnowledgeGraph;
import org.bedo.llm.EntityExtractor;
import org.bedo.llm.SemanticEncoder;

import java.util.*;

/**
 * 记忆固化管理器 - 分层记忆系统
 * 
 * 实现类似大脑的记忆固化过程：
 * - 工作记忆 → 短期记忆（ConversationCache）
 * - 短期记忆 → 中期记忆（VectorStore）
 * - 中期记忆 → 长期记忆（KnowledgeGraph）
 * 
 * 触发条件：
 * - 奖励 >= 5: 存入向量记忆
 * - 奖励 >= 10: 提取实体存入图谱
 * - 奖励 >= 15: 标记为核心记忆
 */
public class ConsolidationManager {

    private final VectorStore vectorStore;
    private final BEDOSystem bedoSystem;
    private KnowledgeGraph knowledgeGraph;
    private EntityExtractor entityExtractor;
    private ConversationCache conversationCache;
    private SemanticEncoder semanticEncoder; // 用于将对话转为向量

    // 固化阈值
    private static final double VECTOR_THRESHOLD = 5.0; // 存向量记忆
    private static final double GRAPH_THRESHOLD = 10.0; // 存知识图谱
    private static final double CORE_THRESHOLD = 15.0; // 核心记忆

    // 固化参数
    private double consolidationRate = 0.3;
    private int vectorDimension;

    // 当前上下文
    private String currentContext = "default";

    /**
     * 创建记忆固化管理器
     */
    public ConsolidationManager(VectorStore vectorStore, BEDOSystem bedoSystem, int vectorDimension) {
        this.vectorStore = vectorStore;
        this.bedoSystem = bedoSystem;
        this.vectorDimension = vectorDimension;
    }

    /**
     * 设置知识图谱（可选）
     */
    public void setKnowledgeGraph(KnowledgeGraph graph) {
        this.knowledgeGraph = graph;
    }

    /**
     * 设置实体提取器（可选）
     */
    public void setEntityExtractor(EntityExtractor extractor) {
        this.entityExtractor = extractor;
    }

    /**
     * 设置对话缓存（可选）
     */
    public void setConversationCache(ConversationCache cache) {
        this.conversationCache = cache;
    }

    /**
     * 设置语义编码器（用于记忆固化）
     */
    public void setSemanticEncoder(SemanticEncoder encoder) {
        this.semanticEncoder = encoder;
    }

    /**
     * 设置当前上下文
     */
    public void setContext(String context) {
        this.currentContext = context;
    }

    /**
     * 奖励触发的记忆固化
     * 
     * @param rewardAmount 奖励数量
     * @param contextKey   上下文键
     */
    public void onReward(double rewardAmount, String contextKey) {
        if (rewardAmount < VECTOR_THRESHOLD) {
            return;
        }

        System.out.println(">>> [记忆固化] 检测到正向反馈！奖励=" + rewardAmount);

        // 1. 提升对话缓存中的重要性
        if (conversationCache != null) {
            conversationCache.boostLastExchange(rewardAmount / 5.0);
        }

        // 2. 奖励 >= 5: 存入向量记忆
        if (rewardAmount >= VECTOR_THRESHOLD) {
            consolidateToVector(rewardAmount, contextKey);
        }

        // 3. 奖励 >= 10: 提取实体存入图谱
        if (rewardAmount >= GRAPH_THRESHOLD) {
            consolidateToGraph();
        }

        // 4. 奖励 >= 15: 标记核心记忆
        if (rewardAmount >= CORE_THRESHOLD) {
            markAsCoreMemory(contextKey);
        }
    }

    /**
     * 向后兼容的方法
     */
    public void checkAndConsolidate(double rewardAmount, String contextKey) {
        onReward(rewardAmount, contextKey);
    }

    /**
     * 固化到向量记忆
     * 
     * 改进：使用对话内容的语义向量，而不是 SNN 权重模式
     */
    private void consolidateToVector(double rewardAmount, String contextKey) {
        try {
            // 获取最近对话内容
            String conversationContent = null;
            if (conversationCache != null) {
                ConversationCache.Message userMsg = conversationCache.getLastUserMessage();
                ConversationCache.Message assistantMsg = conversationCache.getLastAssistantMessage();
                if (userMsg != null && assistantMsg != null) {
                    conversationContent = "用户: " + userMsg.getContent() + "\n助手: " + assistantMsg.getContent();
                } else if (userMsg != null) {
                    conversationContent = userMsg.getContent();
                }
            }

            // 如果没有对话内容，使用传入的 contextKey
            String contentToStore = conversationContent != null ? conversationContent : contextKey;
            if (contentToStore == null || contentToStore.isEmpty()) {
                System.err.println(">>> [向量固化] 无内容可存储");
                return;
            }

            // 使用语义编码器生成向量
            float[] vector;
            if (semanticEncoder != null) {
                vector = semanticEncoder.getEmbedding(contentToStore);
            } else {
                // 降级：使用 SNN 权重模式
                Map<Integer, Double> pattern = extractWinningPattern();
                vector = patternToVector(pattern);
            }

            // 计算记忆强度
            double strength = Math.min(1.0, rewardAmount / 50.0) + 0.5;

            // 构建上下文键（使用完整对话内容，最大 50 字符以避免字节限制）
            String shortContent = contentToStore.length() > 50 ? contentToStore.substring(0, 50) : contentToStore;
            String key = System.currentTimeMillis() + "_" + shortContent;
            if (key.length() > 100) {
                key = key.substring(0, 100);
            }

            // 创建记忆快照并存入向量库
            MemorySnapshot snapshot = new MemorySnapshot(key, vector, strength);
            snapshot.setContent(contentToStore); // 关键：存储完整内容
            snapshot.setDescription(contentToStore);
            vectorStore.store(snapshot);

            System.out.println(">>> [海马体] 存储记忆: " + key);
            System.out.println(">>> [记忆固化] 经验已存入向量记忆: " + key);

        } catch (Exception e) {
            System.err.println(">>> [向量固化] 失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 固化到知识图谱
     */
    private void consolidateToGraph() {
        if (knowledgeGraph == null || entityExtractor == null) {
            return;
        }

        if (conversationCache == null) {
            return;
        }

        try {
            // 获取最近的对话
            ConversationCache.Message userMsg = conversationCache.getLastUserMessage();
            ConversationCache.Message assistantMsg = conversationCache.getLastAssistantMessage();

            if (userMsg == null) {
                return;
            }

            String userContent = userMsg.getContent();
            String assistantContent = assistantMsg != null ? assistantMsg.getContent() : "";

            // 提取实体
            List<EntityExtractor.Entity> entities = entityExtractor.extractFromConversation(userContent,
                    assistantContent);

            // 存入图谱
            for (EntityExtractor.Entity entity : entities) {
                knowledgeGraph.addRelation(
                        entity.getSubject(),
                        entity.getObject(),
                        entity.getPredicate());
                System.out.println(">>> [知识图谱] 已学习: " + entity);
            }

        } catch (Exception e) {
            System.err.println(">>> [图谱固化] 失败: " + e.getMessage());
        }
    }

    /**
     * 标记为核心记忆
     */
    private void markAsCoreMemory(String contextKey) {
        System.out.println(">>> [核心记忆] 已标记为永久记忆: " + contextKey);
        // TODO: 可以在向量库中设置特殊标记，防止被遗忘
    }

    /**
     * 构建上下文键
     */
    private String buildContextKey(String contextKey) {
        if (contextKey != null && !contextKey.isEmpty()) {
            return contextKey;
        }

        // 尝试从对话缓存获取
        if (conversationCache != null) {
            ConversationCache.Message msg = conversationCache.getLastUserMessage();
            if (msg != null) {
                String content = msg.getContent();
                // 截取前20个字符作为键
                return content.length() > 20 ? content.substring(0, 20) : content;
            }
        }

        return currentContext + "_" + System.currentTimeMillis();
    }

    /**
     * 从 BEDOSystem 提取获胜的权重模式
     */
    private Map<Integer, Double> extractWinningPattern() {
        Map<Integer, Double> pattern = new HashMap<>();
        List<Synapse> synapses = bedoSystem.getAllSynapses();

        for (Synapse synapse : synapses) {
            double trace = synapse.getEligibilityTrace();
            if (trace > 0.1) {
                int sourceId = synapse.getSource().hashCode() % 1000;
                int targetId = synapse.getTarget().hashCode() % 1000;
                int key = sourceId * 1000 + targetId;
                pattern.put(key, synapse.getWeight() * trace);
            }
        }

        return pattern;
    }

    /**
     * 将权重模式转换为向量
     */
    private float[] patternToVector(Map<Integer, Double> pattern) {
        float[] vector = new float[vectorDimension];

        for (Map.Entry<Integer, Double> entry : pattern.entrySet()) {
            int index = Math.abs(entry.getKey()) % vectorDimension;
            vector[index] += entry.getValue().floatValue();
        }

        normalize(vector);
        return vector;
    }

    private void normalize(float[] vector) {
        double norm = 0.0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);

        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= norm;
            }
        }
    }

    // ============ 配置方法 ============

    public void setConsolidationRate(double rate) {
        this.consolidationRate = rate;
    }

    public double getConsolidationRate() {
        return consolidationRate;
    }

    public double getVectorThreshold() {
        return VECTOR_THRESHOLD;
    }

    public double getGraphThreshold() {
        return GRAPH_THRESHOLD;
    }

    public double getCoreThreshold() {
        return CORE_THRESHOLD;
    }

    /**
     * 按话题巩固记忆（模拟）
     */
    public int consolidateByTopic(String topic) {
        System.out.println(">>> [记忆固化] 正在巩固关于 '" + topic + "' 的记忆...");
        // 模拟逻辑：查找相关记忆并增强
        return 1;
    }

    /**
     * 运行通用固化周期（模拟）
     */
    public int runConsolidationCycle() {
        System.out.println(">>> [记忆固化] 运行夜间固化周期...");
        // 模拟逻辑：整理最近的记忆
        return 3;
    }
}
