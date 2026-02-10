package org.bedo.llm;

import java.io.IOException;
import java.util.*;

/**
 * 语义编码器 - 将自然语言转换为神经电流
 * 
 * 核心流程：
 * 1. 文本 -> Embedding 向量（通过 Gemini）
 * 2. Embedding -> 稀疏神经电流
 */
public class SemanticEncoder {

    private final GeminiClient geminiClient;

    // 编码参数
    private int targetNeuronCount = 128; // 目标神经元数量
    // 激活检查
    private double activationThreshold = 0.01; // 激活阈值 (降低以适配 Embedding 能量)
    private double currentScale = 30.0; // 电流缩放因子 (提高以增强信号)

    // 缓存最近的 Embedding（避免重复调用 API）
    private final Map<String, float[]> embeddingCache = new LinkedHashMap<String, float[]>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, float[]> eldest) {
            return size() > 100; // 最多缓存
                                 // 100
                                 // 个
        }
    };

    public SemanticEncoder(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    /**
     * 将文本编码为神经电流
     * 
     * @param text 输入文本
     * @return 神经元索引 -> 电流值
     */
    public Map<Integer, Double> encode(String text) throws IOException {
        // 1. 获取 Embedding
        float[] embedding = getEmbedding(text);

        // 2. 转换为稀疏神经电流
        return embeddingToCurrents(embedding);
    }

    /**
     * 获取文本的 Embedding（带缓存）
     */
    public float[] getEmbedding(String text) throws IOException {
        // 检查缓存
        if (embeddingCache.containsKey(text)) {
            return embeddingCache.get(text);
        }

        // 调用 API
        float[] embedding = geminiClient.generateEmbedding(text);
        embeddingCache.put(text, embedding);

        return embedding;
    }

    /**
     * 将 Embedding 向量转换为稀疏神经电流
     * 
     * 改进算法（语义保持）：
     * 1. 使用加权分区映射（而非简单池化）
     * 2. 保持语义相似性：相似的 Embedding 激活相似的神经元
     * 3. 稀疏激活：只激活语义相关的神经元子集
     */
    private Map<Integer, Double> embeddingToCurrents(float[] embedding) {
        Map<Integer, Double> currents = new HashMap<>();

        if (embedding == null || embedding.length == 0) {
            return currents;
        }

        int embeddingDim = embedding.length; // 通常 768

        // 策略1：分区加权激活（保持局部语义）
        int partitionSize = embeddingDim / targetNeuronCount;
        if (partitionSize < 1)
            partitionSize = 1;

        for (int neuronIndex = 0; neuronIndex < targetNeuronCount; neuronIndex++) {
            int startIdx = neuronIndex * partitionSize;
            int endIdx = Math.min(startIdx + partitionSize, embeddingDim);

            // 加权能量聚合（使用绝对值防止正负抵消）
            double absSum = 0.0;
            for (int i = startIdx; i < endIdx; i++) {
                absSum += Math.abs(embedding[i]);
            }

            // 归一化能量
            double avgValue = absSum / (endIdx - startIdx);

            // 激活检查
            if (avgValue >= activationThreshold) {
                double current = (avgValue / activationThreshold) * currentScale; // 线性缩放
                currents.put(neuronIndex, current);
            }
        }
        System.out.println(">>> [DEBUG] Sensory Encoding | Activated Neurons: " + currents.size() + "/"
                + targetNeuronCount + " | Threshold: " + activationThreshold);
        System.out.println(
                ">>> [DEBUG] Sensory Encoding | Activated Neurons: " + currents.size() + "/" + targetNeuronCount);

        // 策略2：添加全局语义神经元（捕捉主题）
        // 使用 embedding 前几个主成分对应的神经元
        double globalSum = 0.0;
        for (float v : embedding) {
            globalSum += v;
        }
        double globalMean = globalSum / embeddingDim;

        // 添加全局语义标记
        if (Math.abs(globalMean) > 0.01) {
            // 用最后几个神经元表示全局语义
            int globalNeuron = Math.min(targetNeuronCount - 1,
                    (int) (((globalMean + 1) / 2) * 10) + (targetNeuronCount - 10));
            currents.merge(globalNeuron, globalMean * currentScale * 2, Double::sum);
        }

        return currents;
    }

    /**
     * 计算两个文本的语义相似度
     */
    public double computeSimilarity(String text1, String text2) throws IOException {
        float[] emb1 = getEmbedding(text1);
        float[] emb2 = getEmbedding(text2);

        return cosineSimilarity(emb1, emb2);
    }

    /**
     * 计算两个文本的神经激活模式相似度（Jaccard + 余弦）
     */
    public double computeNeuralPatternSimilarity(String text1, String text2) throws IOException {
        Map<Integer, Double> pattern1 = encode(text1);
        Map<Integer, Double> pattern2 = encode(text2);

        // Jaccard 相似度（激活的神经元集合重叠度）
        Set<Integer> union = new HashSet<>(pattern1.keySet());
        union.addAll(pattern2.keySet());

        Set<Integer> intersection = new HashSet<>(pattern1.keySet());
        intersection.retainAll(pattern2.keySet());

        double jaccardSim = union.isEmpty() ? 0 : (double) intersection.size() / union.size();

        // 加权余弦相似度（考虑电流强度）
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;

        for (int neuron : union) {
            double v1 = pattern1.getOrDefault(neuron, 0.0);
            double v2 = pattern2.getOrDefault(neuron, 0.0);
            dotProduct += v1 * v2;
            norm1 += v1 * v1;
            norm2 += v2 * v2;
        }

        double cosineSim = (norm1 == 0 || norm2 == 0) ? 0 : dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));

        // 综合相似度
        return 0.3 * jaccardSim + 0.7 * cosineSim;
    }

    /**
     * 余弦相似度
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 批量编码多个文本
     */
    public List<Map<Integer, Double>> encodeBatch(List<String> texts) throws IOException {
        List<Map<Integer, Double>> results = new ArrayList<>();
        for (String text : texts) {
            results.add(encode(text));
        }
        return results;
    }

    // ============ 配置 ============

    public void setTargetNeuronCount(int count) {
        this.targetNeuronCount = count;
    }

    public void setActivationThreshold(double threshold) {
        this.activationThreshold = threshold;
    }

    public void setCurrentScale(double scale) {
        this.currentScale = scale;
    }

    public int getTargetNeuronCount() {
        return targetNeuronCount;
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        embeddingCache.clear();
    }
}
