package org.bedo.llm;

import org.bedo.memory.ConversationCache;
import org.bedo.memory.VectorStore;
import org.bedo.memory.MemorySnapshot;

import java.io.IOException;
import java.util.*;

/**
 * 输出翻译器 - 将神经活动转换为自然语言
 * 
 * 核心流程：
 * 1. 收集 SNN 执行层的脉冲模式
 * 2. 转换为结构化描述
 * 3. 使用 LLM 生成自然语言（带对话历史和长期记忆）
 */
public class OutputTranslator {

    private final GeminiClient geminiClient;
    private ConversationCache conversationCache;
    private VectorStore vectorStore; // 长期记忆
    private SemanticEncoder semanticEncoder; // 用于语义检索

    // 神经元 -> 语义标签映射
    private final Map<Integer, String> neuronLabels = new HashMap<>();

    // 动作映射
    private final Map<Set<Integer>, String> actionPatterns = new HashMap<>();

    public OutputTranslator(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
        initializeDefaultMappings();
    }

    /**
     * 设置对话缓存
     */
    public void setConversationCache(ConversationCache cache) {
        this.conversationCache = cache;
    }

    /**
     * 设置向量存储（用于检索长期记忆）
     */
    public void setVectorStore(VectorStore store) {
        this.vectorStore = store;
    }

    /**
     * 设置语义编码器（用于记忆检索）
     */
    public void setSemanticEncoder(SemanticEncoder encoder) {
        this.semanticEncoder = encoder;
    }

    /**
     * 初始化默认映射
     */
    private void initializeDefaultMappings() {
        // 基本情感神经元
        neuronLabels.put(0, "积极");
        neuronLabels.put(1, "消极");
        neuronLabels.put(2, "好奇");
        neuronLabels.put(3, "警惕");
        neuronLabels.put(4, "满足");

        // 基本动作神经元
        neuronLabels.put(10, "接近");
        neuronLabels.put(11, "回避");
        neuronLabels.put(12, "探索");
        neuronLabels.put(13, "等待");
        neuronLabels.put(14, "请求");
    }

    /**
     * 将脉冲模式翻译为自然语言
     * 
     * @param activeNeurons 活跃神经元集合
     * @param context       上下文信息
     * @return 自然语言输出
     */
    public String translate(Set<Integer> activeNeurons, String context) throws IOException {
        // 1. 生成结构化描述
        String structuredDesc = generateStructuredDescription(activeNeurons);

        // 2. 构建带历史的提示
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一个AI助手。请根据对话历史、长期记忆和神经活动生成友好的回复。\n\n");

        // 添加对话历史（短期记忆）
        if (conversationCache != null && conversationCache.size() > 0) {
            prompt.append("【对话历史】\n");
            prompt.append(conversationCache.getFormattedHistory(10)); // 最近10条
            prompt.append("\n");
        }

        // 添加长期记忆检索结果
        String longTermMemory = retrieveLongTermMemory(context);
        if (longTermMemory != null && !longTermMemory.isEmpty()) {
            prompt.append("【长期记忆】\n");
            prompt.append(longTermMemory);
            prompt.append("\n");
        }

        prompt.append("【当前用户输入】").append(context).append("\n");
        prompt.append("神经活动：").append(structuredDesc).append("\n\n");
        prompt.append("请根据上述信息生成简洁、自然、个性化的回复（一到两句话即可）：");

        return geminiClient.generateText(prompt.toString());
    }

    /**
     * 检索长期记忆
     */
    private String retrieveLongTermMemory(String query) {
        if (vectorStore == null || semanticEncoder == null) {
            return null;
        }

        try {
            // 获取查询的语义向量
            float[] queryVector = semanticEncoder.getEmbedding(query);

            // 在向量库中搜索相关记忆（提高阈值以确保相关性）
            List<MemorySnapshot> memories = vectorStore.searchNearest(queryVector, 0.65, 3);

            if (memories.isEmpty()) {
                System.out.println(">>> [长期记忆] 未找到高相关度记忆");
                return null;
            }

            System.out.println(">>> [长期记忆] 召回 " + memories.size() + " 条相关记忆");

            StringBuilder sb = new StringBuilder();
            for (MemorySnapshot memory : memories) {
                // 关键修正：使用 content 字段获取完整内容
                String content = memory.getContent();
                if (content == null || content.isEmpty()) {
                    // 兼容旧数据
                    content = memory.getContextKey();
                }

                if (content != null && !content.isEmpty()) {
                    // 截断太长的内容（避免 Token 溢出，虽然 8000 字符还是挺长的，这里限制一下用于 Prompt）
                    if (content.length() > 500) {
                        content = content.substring(0, 500) + "...";
                    }
                    sb.append("- ").append(content).append("\n");
                    System.out.println(
                            ">>> [长期记忆] - " + (content.length() > 30 ? content.substring(0, 30) + "..." : content));
                }
            }

            return sb.toString();
        } catch (Exception e) {
            System.err.println(">>> [长期记忆检索] 失败: " + e.getMessage());
            return null;
        }
    }

    /**
     * 快速翻译（不调用 LLM，使用模板）
     */
    public String translateFast(Set<Integer> activeNeurons) {
        // 检查预定义动作模式
        for (Map.Entry<Set<Integer>, String> entry : actionPatterns.entrySet()) {
            if (activeNeurons.containsAll(entry.getKey())) {
                return entry.getValue();
            }
        }

        // 生成基于标签的描述
        List<String> labels = new ArrayList<>();
        for (Integer neuronId : activeNeurons) {
            String label = neuronLabels.get(neuronId);
            if (label != null) {
                labels.add(label);
            }
        }

        if (labels.isEmpty()) {
            return "我正在处理中...";
        }

        return "我感到" + String.join("、", labels) + "。";
    }

    /**
     * 生成结构化描述
     */
    private String generateStructuredDescription(Set<Integer> activeNeurons) {
        StringBuilder desc = new StringBuilder();

        // 情感状态
        List<String> emotions = new ArrayList<>();
        List<String> actions = new ArrayList<>();
        List<Integer> unknownNeurons = new ArrayList<>();

        for (Integer neuronId : activeNeurons) {
            String label = neuronLabels.get(neuronId);
            if (label != null) {
                if (neuronId < 10) {
                    emotions.add(label);
                } else {
                    actions.add(label);
                }
            } else {
                unknownNeurons.add(neuronId);
            }
        }

        if (!emotions.isEmpty()) {
            desc.append("情感状态: ").append(String.join(", ", emotions)).append("; ");
        }
        if (!actions.isEmpty()) {
            desc.append("行动意图: ").append(String.join(", ", actions)).append("; ");
        }
        if (!unknownNeurons.isEmpty()) {
            desc.append("其他激活: 神经元").append(unknownNeurons);
        }

        return desc.toString();
    }

    /**
     * 将脉冲序列翻译为对话
     */
    public String translateSequence(List<Set<Integer>> spikeSequence, String context) throws IOException {
        StringBuilder seqDesc = new StringBuilder();
        seqDesc.append("脉冲序列（时间顺序）:\n");

        for (int i = 0; i < spikeSequence.size(); i++) {
            Set<Integer> frame = spikeSequence.get(i);
            if (!frame.isEmpty()) {
                seqDesc.append(String.format("  时刻%d: %s\n", i, generateStructuredDescription(frame)));
            }
        }

        String prompt = String.format(
                "分析以下神经活动序列，生成一个连贯的回复或行动建议。\n\n%s\n上下文：%s",
                seqDesc, context);

        return geminiClient.generateText(prompt);
    }

    // ============ 映射管理 ============

    /**
     * 添加神经元标签
     */
    public void addNeuronLabel(int neuronId, String label) {
        neuronLabels.put(neuronId, label);
    }

    /**
     * 添加动作模式
     */
    public void addActionPattern(Set<Integer> pattern, String action) {
        actionPatterns.put(pattern, action);
    }

    /**
     * 获取所有神经元标签
     */
    public Map<Integer, String> getNeuronLabels() {
        return new HashMap<>(neuronLabels);
    }
}
