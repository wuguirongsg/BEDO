package org.bedo.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 记忆快照 - 存储在向量数据库中的经验单元
 * 
 * 模拟大脑海马体中的情景记忆：
 * - 记录特定场景下的神经激活模式
 * - 包含时间戳、强度、反馈信息
 * - 支持衰减和强化
 */
public class MemorySnapshot {

    // 唯一标识
    private final String id;

    // 描述（用于调试和日志）
    private String description;

    // 向量表示（Embedding）
    private float[] vector;

    // 当时激活的神经元模式（神经元ID -> 激活强度）
    private Map<Integer, Double> spikePattern;

    // 记忆强度 (0.0 ~ 1.0)
    private double strength;

    // 创建时间戳
    private final long createdAt;

    // 最后访问时间
    private long lastAccessedAt;

    // 正反馈累计
    private int positiveFeedbackCount;

    // 负反馈累计
    private int negativeFeedbackCount;

    // 上下文键（短标识符，用于快速查找/唯一性）
    private String contextKey;

    // 完整内容（存储实际的长文本知识）
    private String content;

    /**
     * 创建新的记忆快照
     */
    public MemorySnapshot(String contextKey, float[] vector, double initialStrength) {
        this.id = UUID.randomUUID().toString();
        this.contextKey = contextKey;
        // 默认 content 与 contextKey 相同，后续通过 setContent 更新
        this.content = contextKey;
        this.vector = vector;
        this.strength = Math.min(1.0, Math.max(0.0, initialStrength));
        this.createdAt = System.currentTimeMillis();
        this.lastAccessedAt = this.createdAt;
        this.spikePattern = new HashMap<>();
        this.positiveFeedbackCount = 0;
        this.negativeFeedbackCount = 0;
    }

    /**
     * 完整构造（从存储恢复）
     */
    /**
     * 完整构造（从存储恢复）
     */
    public MemorySnapshot(String id, String contextKey, String content, float[] vector,
            Map<Integer, Double> spikePattern, double strength,
            long createdAt, long lastAccessedAt,
            int positiveFeedback, int negativeFeedback) {
        this.id = id;
        this.contextKey = contextKey;
        this.content = content != null ? content : contextKey;
        this.vector = vector;
        this.spikePattern = spikePattern != null ? new HashMap<>(spikePattern) : new HashMap<>();
        this.strength = strength;
        this.createdAt = createdAt;
        this.lastAccessedAt = lastAccessedAt;
        this.positiveFeedbackCount = positiveFeedback;
        this.negativeFeedbackCount = negativeFeedback;
    }

    /**
     * 衰减记忆强度
     */
    public void decay(double decayRate) {
        this.strength *= decayRate;
    }

    /**
     * 减少记忆强度
     */
    public void reduceStrength(double factor) {
        this.strength *= factor;
    }

    /**
     * 强化记忆
     */
    public void reinforce(double amount) {
        this.strength = Math.min(1.0, this.strength + amount);
        this.positiveFeedbackCount++;
        this.lastAccessedAt = System.currentTimeMillis();
    }

    /**
     * 记录负反馈
     */
    public void recordNegativeFeedback() {
        this.negativeFeedbackCount++;
        this.lastAccessedAt = System.currentTimeMillis();
    }

    /**
     * 标记为被访问
     */
    public void markAccessed() {
        this.lastAccessedAt = System.currentTimeMillis();
    }

    /**
     * 计算与另一个向量的余弦相似度
     */
    public double cosineSimilarity(float[] other) {
        if (vector == null || other == null || vector.length != other.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < vector.length; i++) {
            dotProduct += vector[i] * other[i];
            normA += vector[i] * vector[i];
            normB += other[i] * other[i];
        }

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 检查记忆是否应该被删除
     */
    public boolean shouldBeDeleted(double deathThreshold) {
        return strength < deathThreshold;
    }

    /**
     * 获取记忆的"可信度"（综合考虑强度和反馈）
     */
    public double getReliability() {
        int totalFeedback = positiveFeedbackCount + negativeFeedbackCount;
        if (totalFeedback == 0) {
            return strength;
        }
        double feedbackRatio = (double) positiveFeedbackCount / totalFeedback;
        return strength * feedbackRatio;
    }

    // ============ Getters & Setters ============

    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public float[] getVector() {
        return vector;
    }

    public void setVector(float[] vector) {
        this.vector = vector;
    }

    public Map<Integer, Double> getSpikePattern() {
        return spikePattern;
    }

    public void setSpikePattern(Map<Integer, Double> spikePattern) {
        this.spikePattern = spikePattern != null ? new HashMap<>(spikePattern) : new HashMap<>();
    }

    public double getStrength() {
        return strength;
    }

    public void setStrength(double strength) {
        this.strength = Math.min(1.0, Math.max(0.0, strength));
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getLastAccessedAt() {
        return lastAccessedAt;
    }

    public int getPositiveFeedbackCount() {
        return positiveFeedbackCount;
    }

    public int getNegativeFeedbackCount() {
        return negativeFeedbackCount;
    }

    public String getContextKey() {
        return contextKey;
    }

    public void setContextKey(String contextKey) {
        this.contextKey = contextKey;
    }

    @Override
    public String toString() {
        String displayContent = content != null ? (content.length() > 20 ? content.substring(0, 20) + "..." : content)
                : contextKey;
        return String.format("MemorySnapshot[key=%s, content=%s, strength=%.2f, +%d/-%d]",
                contextKey, displayContent, strength, positiveFeedbackCount, negativeFeedbackCount);
    }
}
