package org.bedo.reflex;

import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.core.RawSensoryEncoder;
import org.bedo.core.Synapse;
import org.bedo.engine.DopamineModulator;

import java.util.*;

/**
 * 反射管理器 - 潜意识反射系统的核心控制器
 * 
 * 实现从"思考"到"反射"的转化：
 * 1. 管理输入模式到输出标签的映射
 * 2. 评估 SNN 输出置信度
 * 3. 决定是否需要调用 LLM
 * 
 * 核心流程：
 * 输入 → SNN 处理 → 反射输出神经元 → 置信度判断 → 直接响应/调用 LLM
 * 
 * 存储支持（可选）：
 * - Neo4j：存储反射弧结构
 * - Milvus：存储输入向量用于语义匹配
 */
public class ReflexManager {

    // 反射输出神经元（输出标签 -> 神经元）
    private final Map<String, ReflexOutputNeuron> outputNeurons = new HashMap<>();

    // 输入模式到输出的突触连接
    private final List<Synapse> reflexSynapses = new ArrayList<>();

    // 感知区（输入神经元来源）
    private BrainRegion sensoryRegion;

    // 感知编码器（本地，不依赖 API）
    private RawSensoryEncoder encoder;

    // 多巴胺调节器
    private DopamineModulator dopamineModulator;

    // 反射存储（可选，用于持久化）
    private ReflexStorage storage;

    // 置信度阈值（超过此值则认为可直接输出）
    private double confidenceThreshold = 0.15;

    // 响应时间窗口（tick数，超过则调用 LLM）
    private int responseTimeoutTicks = 20;

    // 统计信息
    private int reflexSuccessCount = 0;
    private int llmFallbackCount = 0;

    // LLM 开关（用于测试时断开 LLM）
    private boolean llmEnabled = true;

    // 记录最近的教学，用于持久化
    private String lastPatternId;
    private String lastPatternText;
    private String lastOutputLabel;

    /**
     * 创建反射管理器（纯内存模式）
     */
    public ReflexManager() {
        // 增加感知分辨率：从 64 提升到 4096，防止字符冲突（特别是中文）
        this.encoder = new RawSensoryEncoder(4096);
        this.dopamineModulator = new DopamineModulator();
    }

    /**
     * 创建反射管理器并关联感知区
     */
    public ReflexManager(BrainRegion sensoryRegion) {
        this();
        this.sensoryRegion = sensoryRegion;
    }

    /**
     * 创建反射管理器（带持久化存储）
     */
    public ReflexManager(ReflexStorage storage) {
        this();
        this.storage = storage;
        loadExistingReflexes();
    }

    private void loadExistingReflexes() {
        if (storage == null)
            return;

        try {
            Map<String, Map<String, Double>> reflexes = storage.loadAllReflexes();
            for (Map.Entry<String, Map<String, Double>> entry : reflexes.entrySet()) {
                String pattern = entry.getKey();
                for (Map.Entry<String, Double> out : entry.getValue().entrySet()) {
                    String outputLabel = out.getKey();
                    // 这里我们假设权重是经过标准化或训练的，直接用于创建突触可能需要调整
                    // 暂时简化处理：直接 teach，但这会创建新的 synapses
                    // 更好的方式是直接构造 synapses
                    // 使用存储的权重进行教学
                    // 使用动态权重限制，防止短输入误触长输入的反射
                    // 使用动态权重限制，防止短输入误触长输入的反射
                    // 系数调整为 0.45，确保子集输入的信号总和 (Sum < Threshold)
                    // Hello(5): W=0.09. Signal=1.08. He(2): Signal=0.43 < 0.8. Safe.
                    double recommendedMax = Math.min(0.9, 0.45 / Math.max(1, pattern.length()));
                    double weight = Math.min(entry.getValue().get(outputLabel), recommendedMax);
                    teach(pattern, outputLabel, weight);
                }
            }
            if (!reflexes.isEmpty()) {
                System.out.println(">>> [反射管理器] 已恢复 " + reflexes.size() + " 个反射模式");
            }
        } catch (Exception e) {
            System.err.println(">>> [反射管理器] 恢复失败: " + e.getMessage());
        }
    }

    /**
     * 注册反射输出
     * 
     * @param outputLabel 输出标签（如 "BEDO"）
     * @return 创建的反射输出神经元
     */
    public ReflexOutputNeuron registerOutput(String outputLabel) {
        if (outputNeurons.containsKey(outputLabel)) {
            return outputNeurons.get(outputLabel);
        }

        String neuronId = "reflex_out_" + outputNeurons.size();
        ReflexOutputNeuron neuron = new ReflexOutputNeuron(neuronId, outputLabel);
        outputNeurons.put(outputLabel, neuron);

        System.out.println(">>> [反射管理器] 注册输出: " + outputLabel);
        return neuron;
    }

    /**
     * 尝试反射响应
     * 
     * @param inputPattern 输入模式字符串
     * @param currentTick  当前时钟
     * @return 反射结果（包含是否成功、输出内容、置信度）
     */
    public ReflexResult tryReflex(String inputPattern, long currentTick) {
        return tryReflex(inputPattern, currentTick, null);
    }

    /**
     * 尝试反射响应（支持向量语义匹配）
     */
    public ReflexResult tryReflex(String inputPattern, long currentTick, float[] embedding) {
        // 1. 尝试 SNN 快速反射
        ReflexResult snnResult = trySNNReflex(inputPattern, currentTick);

        // 如果 SNN 很有信心，直接返回
        if (snnResult.isConfident()) {
            return snnResult;
        }

        // 2. 如果 SNN 不自信且有向量数据，尝试语义反射（System 1.5）
        if (storage != null && embedding != null) {
            ReflexResult storageResult = tryStorageReflex(embedding);
            if (storageResult.isConfident() && storageResult.getConfidence() > snnResult.getConfidence()) {
                // 如果语义反射更自信，采用它
                return storageResult;
            }
        }

        return snnResult;
    }

    private ReflexResult trySNNReflex(String inputPattern, long currentTick) {
        // 0. 重置神经元状态（防止上一轮残留的置信度影响本轮）
        for (Neuron n : inputNeurons.values())
            n.reset();
        for (Neuron n : outputNeurons.values())
            n.reset();

        // 1. 编码输入
        Map<Integer, Double> inputCurrents = encoder.encodeAsCurrents(inputPattern);

        if (inputCurrents.isEmpty()) {
            System.out.println("DEBUG: [Reflex] No active input neurons for '" + inputPattern + "'");
            return new ReflexResult(false, null, 0);
        }

        // 2. 通过突触传递信号到输出神经元
        propagateToOutputs(inputCurrents, currentTick);

        // 3. 处理输出神经元动力学并找到最佳输出
        ReflexOutputNeuron bestOutput = null;
        double bestConfidence = 0.0;

        // System.out.println("DEBUG: [Reflex] Checking " + outputNeurons.size() + "
        // outputs...");

        for (ReflexOutputNeuron neuron : outputNeurons.values()) {
            // 输入电流已通过 propagateToOutputs 传递到神经元
            neuron.processDynamics(0, currentTick);
            double conf = neuron.getConfidence();

            /*
             * if (conf > 0.05) {
             * System.out.println("DEBUG: [Reflex] Output '" + neuron.getOutputLabel() +
             * "' confidence="
             * + String.format("%.3f", conf) + " (V=" + String.format("%.3f",
             * neuron.getVoltage()) + ")");
             * }
             */

            if (conf > bestConfidence) {
                bestConfidence = conf;
                bestOutput = neuron;
            }
        }

        // 4. 判断是否达到反射阈值
        if (bestOutput != null && bestConfidence >= confidenceThreshold) {
            reflexSuccessCount++;
            return new ReflexResult(true, bestOutput.getOutputLabel(), bestConfidence);
        } else {
            if (bestOutput != null) {
                // System.out.println("DEBUG: [Reflex] Best match '" +
                // bestOutput.getOutputLabel() + "' with conf " + bestConfidence + " < " +
                // confidenceThreshold);
            }
        }

        // 5. 反射失败
        return new ReflexResult(false, null, bestConfidence);
    }

    private ReflexResult tryStorageReflex(float[] embedding) {
        // 查寻最近的模式
        List<String> similarPatterns = storage.findSimilarPatterns(embedding, 0.85, 1);

        if (similarPatterns.isEmpty()) {
            return new ReflexResult(false, null, 0.0);
        }

        String bestPatternId = similarPatterns.get(0);
        Map<String, Double> outputs = storage.getReflexOutputs(bestPatternId);

        String bestLabel = null;
        double maxWeight = 0.0;

        for (Map.Entry<String, Double> entry : outputs.entrySet()) {
            if (entry.getValue() > maxWeight) {
                maxWeight = entry.getValue();
                bestLabel = entry.getKey();
            }
        }

        if (bestLabel != null && maxWeight >= confidenceThreshold) {
            System.out.println(">>> [潜意识] 语义检索命中: " + bestPatternId + " -> " + bestLabel);
            return new ReflexResult(true, bestLabel, maxWeight);
        }

        return new ReflexResult(false, null, maxWeight);
    }

    /**
     * 将输入电流通过突触传递到输出神经元
     * 
     * 关键流程：
     * 1. 输入电流激活输入神经元
     * 2. 输入神经元放电
     * 3. 突触将信号（权重 × 输入）传递到输出神经元
     */
    private void propagateToOutputs(Map<Integer, Double> inputCurrents, long currentTick) {
        // 按照输入神经元分组收集相关突触
        Map<Integer, List<Synapse>> synapsesByInput = new HashMap<>();
        for (Synapse synapse : reflexSynapses) {
            if (synapse.isDead())
                continue;

            String sourceId = synapse.getSource().getId();
            try {
                int sourceIndex = Integer.parseInt(sourceId.replace("sensory_", ""));
                synapsesByInput.computeIfAbsent(sourceIndex, k -> new ArrayList<>()).add(synapse);
            } catch (NumberFormatException ignored) {
            }
        }

        // 对每个有输入的神经元，激活并通过突触传递信号
        for (Map.Entry<Integer, Double> entry : inputCurrents.entrySet()) {
            int inputIndex = entry.getKey();
            double inputCurrent = entry.getValue();

            List<Synapse> synapses = synapsesByInput.get(inputIndex);
            if (synapses == null)
                continue;

            // 获取输入神经元
            Neuron inputNeuron = inputNeurons.get(inputIndex);
            if (inputNeuron == null)
                continue;

            // 输入神经元接收电流并处理动力学
            inputNeuron.addInputCurrent(inputCurrent);
            boolean fired = inputNeuron.processDynamics(0, currentTick);

            // 如果输入神经元放电，通过突触传递信号到输出神经元
            // 即使没放电，只要有输入，也传递一定比例的信号（模拟亚阈值传递）
            for (Synapse synapse : synapses) {
                double weight = synapse.getWeight();
                // 信号强度 = 权重 × 输入电流 × 放电增益
                double signalStrength = weight * inputCurrent * (fired ? 2.0 : 0.5);
                synapse.getTarget().addInputCurrent(signalStrength);

                // 增加资格迹（为后续强化做准备）
                synapse.boostTrace(inputCurrent * 0.5);
            }
        }
    }

    /**
     * 教学：建立输入模式到输出的反射连接
     * 
     * @param inputPattern   输入模式（如 "Name?"）
     * @param expectedOutput 期望输出（如 "BEDO"）
     */
    public void teach(String inputPattern, String expectedOutput) {
        // 动态计算权重：越长的模式，单个突触的权重不仅要低，还要能保证总强度超过阈值
        // 目标：TotalSignal ≈ 1.1 (阈值 0.8 的 1.3倍)
        // Weight = 0.45 / Length
        double dynamicWeight = Math.min(0.9, 0.45 / Math.max(1, inputPattern.length()));
        teach(inputPattern, expectedOutput, dynamicWeight);
    }

    /**
     * 强化学习：基于反馈强化或创建反射
     * 
     * @param inputPattern 输入
     * @param output       输出
     * @param strength     强化强度 (正值奖励，负值惩罚)
     */
    public void reinforce(String inputPattern, String output, double strength) {
        // 1. 如果是惩罚，且存在该反射，则削弱权重
        if (strength < 0) {
            // TODO: 实现抑制/遗忘逻辑
            // 当前简化：仅包含正向学习
            return;
        }

        // 2. 只有当奖励足够高时才形成长期记忆 (模拟 LTP 长时程增强)
        if (strength < 2.0) {
            return;
        }

        // 3. 计算新权重 (Sigmoid 增长)
        // 基础权重 0.3, 每次奖励增加一些，最大 0.95
        double currentWeight = 0.3;

        // 尝试查找现有权重
        // 这里需要更复杂的逻辑来查找确切的突触，简化起见，我们直接覆写
        // 实际应用中应该先查询 Graph 或 Memory 里的当前权重

        double newWeight = Math.min(0.98, currentWeight + (strength / 20.0));

        // 4. 调用教学逻辑 (内存 + 持久化)
        teach(inputPattern, output, newWeight);

        // 5. 持久化到 Storage
        if (storage != null) {
            // 保存反射弧结构
            // 使用简化的 ID 生成策略
            String patternId = UUID.nameUUIDFromBytes(inputPattern.getBytes()).toString();
            storage.saveReflex(patternId, inputPattern, output, newWeight);

            // 保存语义向量 (如果还没有的话)
            // 注意：这里需要 embedding，如果调用方能提供最好，否则需要重新生成
            // 为简化，暂不在此处自动保存向量，依赖外部 savePatternVector
        }

        System.out.printf(">>> [潜意识] 强化学习: '%s' -> '%s' (权重升至 %.2f)%n", inputPattern, output, newWeight);
    }

    /**
     * 教学：建立输入模式到输出的反射连接（指定权重）
     */
    public void teach(String inputPattern, String expectedOutput, double weight) {
        // 1. 确保输出神经元存在
        ReflexOutputNeuron outputNeuron = registerOutput(expectedOutput);

        // 2. 编码输入模式
        Map<Integer, Double> inputCurrents = encoder.encodeAsCurrents(inputPattern);

        // 3. 为每个活跃的输入神经元建立到输出的连接
        for (Integer inputIndex : inputCurrents.keySet()) {
            // 创建虚拟输入神经元（如果尚未存在）
            Neuron inputNeuron = getOrCreateInputNeuron(inputIndex);

            // 检查是否已有连接
            boolean exists = reflexSynapses.stream()
                    .anyMatch(s -> s.getSource().equals(inputNeuron) && s.getTarget().equals(outputNeuron));

            if (!exists) {
                // 创建新突触
                Synapse synapse = new Synapse(inputNeuron, outputNeuron, weight);
                reflexSynapses.add(synapse);
            }
        }

        System.out.printf(">>> [反射管理器] 教学: '%s' -> '%s' (权重=%.2f)%n", inputPattern, expectedOutput, weight);
    }

    /**
     * 强化：对刚刚的反射路径给予奖励
     * 
     * @param reward 奖励值（正值强化，负值削弱）
     */
    public void reinforce(double reward) {
        dopamineModulator.modulate(reflexSynapses, reward);
        System.out.println(">>> [反射管理器] 强化: " + reward);
    }

    /**
     * 获取或创建输入神经元
     */
    private final Map<Integer, Neuron> inputNeurons = new HashMap<>();

    private Neuron getOrCreateInputNeuron(int index) {
        return inputNeurons.computeIfAbsent(index, i -> {
            return new Neuron("sensory_" + i);
        });
    }

    /**
     * 运行一个 tick（衰减资格迹）
     */
    public void tick() {
        dopamineModulator.decayAllTraces(reflexSynapses);
    }

    /**
     * 获取所有反射突触
     */
    public List<Synapse> getReflexSynapses() {
        return reflexSynapses;
    }

    /**
     * 获取统计信息
     */
    public String getStats() {
        int total = reflexSuccessCount + llmFallbackCount;
        double rate = total > 0 ? (reflexSuccessCount * 100.0 / total) : 0;
        return String.format("反射成功: %d, LLM回退: %d, 成功率: %.1f%%",
                reflexSuccessCount, llmFallbackCount, rate);
    }

    /**
     * 打印突触状态
     */
    public void printSynapseStatus() {
        System.out.println("\n>>> [反射突触状态]");
        for (Synapse s : reflexSynapses) {
            System.out.printf("  %s: 权重=%.3f, 资格迹=%.3f%n",
                    s.getId(), s.getWeight(), s.getEligibilityTrace());
        }
    }

    /**
     * 打印输出神经元状态
     */
    public void printOutputStatus() {
        System.out.println("\n>>> [反射输出神经元状态]");
        for (ReflexOutputNeuron neuron : outputNeurons.values()) {
            System.out.println("  " + neuron);
        }
    }

    // ============ Getters & Setters ============

    public void setConfidenceThreshold(double threshold) {
        this.confidenceThreshold = threshold;
    }

    public double getConfidenceThreshold() {
        return confidenceThreshold;
    }

    public void setLLMEnabled(boolean enabled) {
        this.llmEnabled = enabled;
    }

    public boolean isLLMEnabled() {
        return llmEnabled;
    }

    public void setEncoder(RawSensoryEncoder encoder) {
        this.encoder = encoder;
    }

    public int getReflexSuccessCount() {
        return reflexSuccessCount;
    }

    public int getLLMFallbackCount() {
        return llmFallbackCount;
    }

    public Map<String, ReflexOutputNeuron> getOutputNeurons() {
        return outputNeurons;
    }

    /**
     * 重置状态
     */
    public void reset() {
        for (ReflexOutputNeuron neuron : outputNeurons.values()) {
            neuron.reset();
        }
        for (Neuron neuron : inputNeurons.values()) {
            neuron.reset();
        }
        reflexSuccessCount = 0;
        llmFallbackCount = 0;
    }

    @Override
    public String toString() {
        return String.format("ReflexManager[outputs=%d, synapses=%d, %s]",
                outputNeurons.size(), reflexSynapses.size(), getStats());
    }
}
