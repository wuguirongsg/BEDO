package org.bedo.engine;

import org.bedo.llm.GeminiClient;
import org.bedo.llm.SemanticEncoder;
import org.bedo.llm.EntityExtractor;
import org.bedo.memory.VectorStore;
import org.bedo.memory.MemorySnapshot;
import org.bedo.graph.KnowledgeGraph;

import java.util.*;

/**
 * 自主探索引擎 - 好奇心驱动的主动学习
 * 
 * 核心流程：
 * 1. 从 CuriosityModule 获取高好奇心话题
 * 2. 生成探索问题
 * 3. 调用 LLM 获取知识
 * 4. 通过 SNN 记忆重播巩固
 * 5. 存入知识图谱和向量记忆
 */
public class AutonomousExplorer {

    private final GeminiClient geminiClient;
    private final SemanticEncoder semanticEncoder;
    private final MemoryReplayEngine replayEngine;
    private final VectorStore vectorStore;
    private final EntityExtractor entityExtractor;
    private final KnowledgeGraph knowledgeGraph;

    // 统计
    private int explorationCount = 0;
    private long lastExplorationTime = 0;

    public AutonomousExplorer(
            GeminiClient geminiClient,
            SemanticEncoder semanticEncoder,
            MemoryReplayEngine replayEngine,
            VectorStore vectorStore,
            EntityExtractor entityExtractor,
            KnowledgeGraph knowledgeGraph) {
        this.geminiClient = geminiClient;
        this.semanticEncoder = semanticEncoder;
        this.replayEngine = replayEngine;
        this.vectorStore = vectorStore;
        this.entityExtractor = entityExtractor;
        this.knowledgeGraph = knowledgeGraph;
    }

    /**
     * 探索维度 (5W1H)
     */
    public enum ExplorationDimension {
        WHAT("定义与概念"),
        WHY("原理与原因"),
        HOW("机制与方法"),
        WHEN("时间与条件"),
        WHERE("场景与应用"),
        WHO("主体与对象");

        final String description;

        ExplorationDimension(String description) {
            this.description = description;
        }
    }

    /**
     * 探索一个话题 (入口)
     */
    public boolean explore(String topic) {
        return exploreDeeply(topic, 0);
    }

    /**
     * 深度递归探索
     */
    private boolean exploreDeeply(String topic, int depth) {
        if (geminiClient == null || topic == null || topic.isEmpty() || depth > 2) {
            return false;
        }

        try {
            System.out.println("\n>>> [自主探索] =============================");
            System.out.println(">>> [自主探索] 话题: " + topic + " (深度: " + depth + ")");

            // 1. 确定探索维度
            // 深度0优先 WHAT/WHY，深度1优先 HOW/WHERE
            ExplorationDimension dim = selectDimension(depth);

            // 2. 生成探索问题
            String question = generateExplorationQuestion(topic, dim);
            System.out.println(">>> [自主探索] 维度: " + dim + " | 问题: " + question);

            // 3. 调用 LLM 获取答案
            String knowledge = learnFromLLM(question);
            System.out.println(">>> [自主探索] 知识: " +
                    knowledge.substring(0, Math.min(100, knowledge.length())) + "...");

            // 4. 合并存储
            String fullContent = "自主学习[" + dim + "]: " + topic + "\n知识: " + knowledge;

            // SNN 巩固
            if (replayEngine != null)
                replayEngine.learnNewKnowledge(knowledge, 1.5);

            // 向量存储
            if (vectorStore != null)
                storeToVectorMemory(topic, fullContent);

            // 图谱更新
            if (entityExtractor != null)
                extractAndStoreKnowledge(topic, knowledge);

            // 5. 递归挖掘：根据回答中的关键词决定是否深入
            if (depth < 1 && knowledge.length() > 50) {
                // 简单启发式：如果知识很丰富，尝试追问 HOW
                // 实际应该提取知识中的新实体进行递归，这里简化为追问同一话题的不同维度
                exploreDeeply(topic, depth + 1);
            }

            explorationCount++;
            lastExplorationTime = System.currentTimeMillis();

            System.out.println(">>> [自主探索] 完成 <<<\n");
            return true;

        } catch (Exception e) {
            System.err.println(">>> [自主探索] 失败: " + e.getMessage());
            return false;
        }
    }

    private ExplorationDimension selectDimension(int depth) {
        if (depth == 0) {
            // 初始阶段：了解是什么、为什么
            return Math.random() > 0.5 ? ExplorationDimension.WHAT : ExplorationDimension.WHY;
        } else {
            // 深入阶段：了解怎么做、什么场景
            return Math.random() > 0.5 ? ExplorationDimension.HOW : ExplorationDimension.WHERE;
        }
    }

    private String generateExplorationQuestion(String topic, ExplorationDimension dim) {
        switch (dim) {
            case WHAT:
                return "什么是" + topic + "？请定义核心概念。";
            case WHY:
                return "为什么" + topic + "很重要？它的存在原因是什么？";
            case HOW:
                return "如何实现" + topic + "？它的工作机制是怎样的？";
            case WHEN:
                return "在什么情况下会使用" + topic + "？";
            case WHERE:
                return "哪些领域或场景应用了" + topic + "？";
            case WHO:
                return "谁提出了" + topic + "？涉及哪些关键人物或实体？";
            default:
                return "此时此刻，我想了解关于" + topic + "的更多信息。";
        }
    }

    /**
     * 调用 LLM 学习
     */
    private String learnFromLLM(String question) throws Exception {
        String prompt = "你是一个深度思考的知识专家。请用专业但易懂的语言回答，控制在 100 字以内：\n" + question;
        return geminiClient.generateText(prompt);
    }

    /**
     * 存入向量记忆
     */
    private void storeToVectorMemory(String topic, String fullContent) throws Exception {
        float[] vector = semanticEncoder.getEmbedding(fullContent);

        // 生成短 Key
        String shortDesc = topic + "_" + System.currentTimeMillis();
        MemorySnapshot snapshot = new MemorySnapshot(shortDesc, vector, 0.8);
        snapshot.setContent(fullContent); // 存储完整内容
        vectorStore.store(snapshot);

        System.out.println(">>> [自主探索] 已存入向量记忆");
    }

    /**
     * 提取知识存入图谱
     */
    private void extractAndStoreKnowledge(String topic, String knowledge) {
        try {
            String relationPrompt = String.format(
                    "从以下文本提取实体关系，格式为 JSON 数组: [{\"subject\":\"\", \"relation\":\"\", \"object\":\"\"}]\n" +
                            "话题: %s\n知识: %s\n只返回 JSON，不要其他内容。",
                    topic, knowledge);

            String result = geminiClient.generateText(relationPrompt);

            // 简化处理：尝试解析并存储
            if (result.contains("subject") && result.contains("relation")) {
                // 提取关键实体存入图谱
                knowledgeGraph.upsertNode("TOPIC", topic,
                        Map.of("source", "autonomous_learning",
                                "learned_at", System.currentTimeMillis()));
                System.out.println(">>> [自主探索] 已更新知识图谱");
            }
        } catch (Exception e) {
            // 图谱更新失败不影响主流程
            System.err.println(">>> [自主探索] 图谱更新失败: " + e.getMessage());
        }
    }

    // ============ 统计 ============

    public int getExplorationCount() {
        return explorationCount;
    }

    public long getLastExplorationTime() {
        return lastExplorationTime;
    }

    public String getStatusSummary() {
        long timeSinceLastExplore = System.currentTimeMillis() - lastExplorationTime;
        String timeStr = lastExplorationTime == 0 ? "从未" : (timeSinceLastExplore / 1000) + "秒前";
        return String.format("自主探索[总计: %d, 上次: %s]", explorationCount, timeStr);
    }
}
