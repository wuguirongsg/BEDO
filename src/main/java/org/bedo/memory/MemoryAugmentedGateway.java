package org.bedo.memory;

import java.util.*;

/**
 * 记忆增强网关 - 融合现实输入和经验回忆
 * 
 * 核心公式：I_total = α * I_real + β * I_memory
 * 
 * 这个网关是感知层的前置处理器：
 * - 现实电流：来自当前输入的直接编码
 * - 记忆电流：来自向量库中相似往事的激活模式
 */
public class MemoryAugmentedGateway {

    private final VectorStore vectorStore;

    // 融合权重
    private double realityWeight = 0.6; // α - 对现实的关注度
    private double memoryWeight = 0.4; // β - 对经验的依赖度

    // 相似度阈值
    private double recallThreshold = 0.7; // 低于此值不触发回忆

    // 惊奇度检测
    private double lastPredictedOutcome = 0.0;
    private double surpriseLevel = 0.0;

    // 统计
    private int totalRecalls = 0;
    private int successfulRecalls = 0;

    public MemoryAugmentedGateway(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * 处理输入 - 融合现实和记忆
     * 
     * @param realCurrents 现实电流（神经元索引 -> 电流值）
     * @param inputVector  输入的向量表示（用于向量搜索）
     * @return 融合后的电流
     */
    public Map<Integer, Double> processInput(Map<Integer, Double> realCurrents, float[] inputVector) {
        Map<Integer, Double> combinedCurrents = new HashMap<>();

        // 1. 添加现实电流（带权重）
        for (Map.Entry<Integer, Double> entry : realCurrents.entrySet()) {
            combinedCurrents.put(entry.getKey(), entry.getValue() * realityWeight);
        }

        // 2. 尝试从记忆中召回
        try {
            List<MemorySnapshot> memories = vectorStore.searchNearest(inputVector, recallThreshold, 1);

            if (!memories.isEmpty()) {
                MemorySnapshot memory = memories.get(0);
                totalRecalls++;

                System.out.println(">>> [似曾相识] 唤醒往事: " + memory.getContextKey() +
                        " (强度=" + String.format("%.2f", memory.getStrength()) + ")");

                // 标记为已访问
                memory.markAccessed();

                // 添加记忆电流
                Map<Integer, Double> memoryPattern = memory.getSpikePattern();
                if (memoryPattern != null) {
                    for (Map.Entry<Integer, Double> entry : memoryPattern.entrySet()) {
                        double memoryCurrent = entry.getValue() * memoryWeight * memory.getStrength();
                        combinedCurrents.merge(entry.getKey(), memoryCurrent, Double::sum);
                    }
                    successfulRecalls++;
                }

                // 记录预测结果（用于惊奇度检测）
                lastPredictedOutcome = memory.getReliability();
            }

        } catch (Exception e) {
            System.err.println(">>> [记忆召回] 失败: " + e.getMessage());
        }

        return combinedCurrents;
    }

    /**
     * 简化版：直接从文本处理
     */
    public Map<Integer, Double> processText(String text, float[] textVector) {
        // 将文本编码为基本电流
        Map<Integer, Double> realCurrents = encodeText(text);
        return processInput(realCurrents, textVector);
    }

    /**
     * 简单的文本编码（字符 -> 神经元索引）
     */
    private Map<Integer, Double> encodeText(String text) {
        Map<Integer, Double> currents = new HashMap<>();
        for (int i = 0; i < text.length(); i++) {
            int neuronIndex = text.charAt(i) % 128; // 映射到 128 个神经元
            currents.merge(neuronIndex, 1.0, Double::sum);
        }
        return currents;
    }

    /**
     * 计算惊奇度 - 当现实与预期不符时
     * 
     * @param actualOutcome 实际结果（正 = 好，负 = 坏）
     * @return 惊奇度 (0.0 ~ 1.0)
     */
    public double calculateSurprise(double actualOutcome) {
        if (lastPredictedOutcome == 0) {
            return 0.0;
        }

        // 惊奇度 = |实际 - 预期| / max(|预期|, 1)
        surpriseLevel = Math.abs(actualOutcome - lastPredictedOutcome)
                / Math.max(Math.abs(lastPredictedOutcome), 1.0);

        surpriseLevel = Math.min(1.0, surpriseLevel);

        if (surpriseLevel > 0.5) {
            System.out.println(">>> [惊奇] 现实与预期差异较大！惊奇度=" +
                    String.format("%.2f", surpriseLevel));

            // 高惊奇度时，降低记忆权重，增加学习权重
            adjustWeightsForSurprise();
        }

        return surpriseLevel;
    }

    /**
     * 根据惊奇度调整权重
     */
    private void adjustWeightsForSurprise() {
        if (surpriseLevel > 0.8) {
            // 非常惊讶：几乎不信任记忆
            memoryWeight = 0.1;
            realityWeight = 0.9;
            System.out.println(">>> [适应] 切换到学习模式（记忆权重降至 0.1）");
        } else if (surpriseLevel > 0.5) {
            // 中等惊讶：减少记忆依赖
            memoryWeight = 0.25;
            realityWeight = 0.75;
        }
        // 惊奇度低时保持默认权重
    }

    /**
     * 重置权重到默认值
     */
    public void resetWeights() {
        this.realityWeight = 0.6;
        this.memoryWeight = 0.4;
    }

    // ============ 配置方法 ============

    public void setRealityWeight(double weight) {
        this.realityWeight = weight;
    }

    public void setMemoryWeight(double weight) {
        this.memoryWeight = weight;
    }

    public void setRecallThreshold(double threshold) {
        this.recallThreshold = threshold;
    }

    public double getRealityWeight() {
        return realityWeight;
    }

    public double getMemoryWeight() {
        return memoryWeight;
    }

    public double getSurpriseLevel() {
        return surpriseLevel;
    }

    // ============ 统计 ============

    public int getTotalRecalls() {
        return totalRecalls;
    }

    public int getSuccessfulRecalls() {
        return successfulRecalls;
    }

    public double getRecallSuccessRate() {
        return totalRecalls > 0 ? (double) successfulRecalls / totalRecalls : 0.0;
    }
}
