package org.bedo.engine;

import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.core.Synapse;
import org.bedo.core.TemporalBuffer;
import org.bedo.core.TemporalBuffer.CausalChain;
import org.bedo.core.TemporalBuffer.TemporalEvent;

import java.util.*;

/**
 * 条件反射学习引擎 - 模拟巴甫洛夫条件反射
 * 
 * 核心原理（巴甫洛夫实验）：
 * 1. 铃声（中性刺激）+ 食物（无条件刺激）→ 流口水（无条件反应）
 * 2. 多次配对后...
 * 3. 只有铃声 → 流口水（条件反应）
 * 
 * 关键机制：
 * 1. 时序关联：中性刺激必须在无条件刺激之前出现
 * 2. 延迟奖励：结果发生时才给奖励，资格迹标记了参与者
 * 3. 重复强化：多次经历后连接越来越强
 * 4. 预测形成：最终中性刺激能预测结果
 */
public class ConditionalReflexEngine {

    // 时序缓冲区
    private final TemporalBuffer temporalBuffer;

    // 学习参数
    private double learningRate = 0.1; // 学习率
    private double traceDecayRate = 0.98; // 资格迹衰减率（比原来的0.9慢很多）
    private int maxCausalDelay = 50; // 最大因果延迟（tick数）

    // 预测状态
    private final Map<String, Double> predictionConfidence = new HashMap<>();

    // 学习统计
    private int totalAssociationsLearned = 0;
    private int totalPredictionsMade = 0;
    private int correctPredictions = 0;

    /**
     * 创建条件反射学习引擎
     */
    public ConditionalReflexEngine() {
        this.temporalBuffer = new TemporalBuffer(500);
    }

    /**
     * 创建条件反射学习引擎（使用外部时序缓冲区）
     */
    public ConditionalReflexEngine(TemporalBuffer buffer) {
        this.temporalBuffer = buffer;
    }

    /**
     * 处理感知输入（条件刺激/中性刺激）
     * 
     * @param stimulusId    刺激标识
     * @param activeNeurons 激活的神经元集合
     * @param synapses      相关突触列表
     */
    public void onStimulusReceived(String stimulusId, Set<Integer> activeNeurons, List<Synapse> synapses) {
        // 1. 记录事件到时序缓冲区
        temporalBuffer.recordEvent("STIMULUS:" + stimulusId, activeNeurons);

        // 2. 开始因果链追踪
        TemporalEvent event = new TemporalEvent(
                temporalBuffer.getCurrentTick(),
                "STIMULUS:" + stimulusId,
                activeNeurons);
        temporalBuffer.startCausalChain(event, maxCausalDelay);

        // 3. 增加相关突触的资格迹
        // 修复：为所有来自感知区的活跃神经元相关的突触增加资格迹
        int boostCount = 0;
        for (Synapse synapse : synapses) {
            if (synapse.isDead())
                continue;

            // 检查突触源神经元是否属于感知区且被激活
            int sourceId = getSynapseSourceId(synapse);
            String sourceRegion = synapse.getSource().getId();

            // 如果源神经元在感知区且其索引在激活神经元集合中
            if (sourceRegion.startsWith("Sensory") && activeNeurons.contains(sourceId)) {
                increaseEligibilityTrace(synapse);
                boostCount++;
            }
        }

        // 调试输出
        if (boostCount > 0) {
            System.out.printf("  >> 刺激 %s: 激活 %d 个神经元, 增强 %d 个突触%n",
                    stimulusId, activeNeurons.size(), boostCount);
        } else if (!activeNeurons.isEmpty()) {
            // 详细调试：为什么没有匹配到突触
            System.out.printf("  >> 刺激 %s: 激活神经元 %s, 未匹配感知区突触 (总突触=%d)%n",
                    stimulusId, activeNeurons, synapses.size());
        }

        // 4. 检查是否可以做预测
        checkAndMakePrediction(stimulusId, synapses);
    }

    /**
     * 处理结果发生（无条件刺激/奖惩）
     * 
     * @param outcomeId 结果标识
     * @param reward    奖励值（正=好，负=坏，0=中性）
     * @param synapses  相关突触列表
     */
    public void onOutcomeOccurred(String outcomeId, double reward, List<Synapse> synapses) {
        // 1. 记录结果事件
        temporalBuffer.recordEvent("OUTCOME:" + outcomeId, new HashSet<>());

        // 2. 完成所有等待中的因果链
        List<CausalChain> completedChains = temporalBuffer.completeCausalChains(
                "OUTCOME:" + outcomeId, reward);

        // 3. 应用延迟奖励：强化因果链中的突触
        for (CausalChain chain : completedChains) {
            applyDelayedReward(chain, synapses, reward);
            totalAssociationsLearned++;
        }

        // 4. 更新预测置信度
        updatePredictionConfidence(completedChains, reward);
    }

    /**
     * 应用延迟奖励 - 核心学习机制
     * 
     * 根据资格迹分配奖励：资格迹越高的突触获得越多强化
     */
    private void applyDelayedReward(CausalChain chain, List<Synapse> synapses, double reward) {
        Set<Integer> causeNeurons = chain.getCauseEvent().getActiveNeurons();
        long delay = chain.getDelay();

        // 延迟衰减因子：延迟越久，学习效果越弱
        double delayFactor = Math.exp(-delay / (double) maxCausalDelay);

        for (Synapse synapse : synapses) {
            if (synapse.isDead())
                continue;

            double trace = synapse.getEligibilityTrace();
            if (trace > 0.01) {
                // 资格迹越高，获得的权重变化越大
                double deltaWeight = trace * reward * learningRate * delayFactor;

                double newWeight = synapse.getWeight() + deltaWeight;
                synapse.setWeight(newWeight);

                // 记录适应度（用于进化）
                if (reward > 0) {
                    synapse.addFitness(trace * reward);
                }
            }
        }

        System.out.printf("  >> 因果学习: %s -> %s (delay=%d, reward=%.1f, factor=%.2f)%n",
                chain.getCauseEvent().getEventType(),
                chain.getEffectEventType(),
                delay, reward, delayFactor);
    }

    /**
     * 增加资格迹 - 标记该突触参与了当前刺激
     */
    private void increaseEligibilityTrace(Synapse synapse) {
        // 直接增加资格迹，标记该突触参与了当前刺激
        synapse.boostTrace(1.0);
    }

    /**
     * 检查并做出预测
     */
    private void checkAndMakePrediction(String stimulusId, List<Synapse> synapses) {
        // 基于历史共现率做预测
        for (String outcomeId : predictionConfidence.keySet()) {
            double cooccurrence = temporalBuffer.calculateCooccurrence(
                    "STIMULUS:" + stimulusId,
                    "OUTCOME:" + outcomeId,
                    maxCausalDelay);

            if (cooccurrence > 0.5) {
                // 高共现率，做出预测
                System.out.printf("  >> 预测: %s -> %s (置信度=%.1f%%)%n",
                        stimulusId, outcomeId, cooccurrence * 100);
                totalPredictionsMade++;
            }
        }
    }

    /**
     * 更新预测置信度
     */
    private void updatePredictionConfidence(List<CausalChain> chains, double reward) {
        for (CausalChain chain : chains) {
            String key = chain.getCauseEvent().getEventType() + "->" + chain.getEffectEventType();
            double current = predictionConfidence.getOrDefault(key, 0.0);

            // 正奖励增加置信度，负奖励降低置信度
            double update = reward > 0 ? 0.1 : -0.05;
            predictionConfidence.put(key, Math.max(0, Math.min(1, current + update)));
        }
    }

    /**
     * 衰减所有突触的资格迹
     */
    public void decayTraces(List<Synapse> synapses) {
        // 使用更慢的衰减率
        for (Synapse synapse : synapses) {
            if (!synapse.isDead()) {
                // 手动应用慢衰减
                // 注意：这需要 Synapse 类暴露资格迹的setter
                synapse.decayTrace();
            }
        }
    }

    /**
     * 推进时钟
     */
    public void tick() {
        temporalBuffer.tick();
    }

    /**
     * 获取突触源神经元ID
     */
    private int getSynapseSourceId(Synapse synapse) {
        String id = synapse.getSource().getId();
        // 假设ID格式为 "Region_N0", "Region_N1" 等
        try {
            int idx = id.lastIndexOf('N');
            if (idx >= 0) {
                return Integer.parseInt(id.substring(idx + 1));
            }
        } catch (Exception e) {
            // ignore
        }
        return -1;
    }

    /**
     * 验证之前的预测是否正确
     */
    public void validatePrediction(String stimulusId, String outcomeId, boolean outcomeOccurred) {
        String key = "STIMULUS:" + stimulusId + "->OUTCOME:" + outcomeId;
        double confidence = predictionConfidence.getOrDefault(key, 0.0);

        boolean predicted = confidence > 0.5;

        if (predicted == outcomeOccurred) {
            correctPredictions++;
        }
    }

    // ============ 配置方法 ============

    public void setLearningRate(double rate) {
        this.learningRate = rate;
    }

    public void setTraceDecayRate(double rate) {
        this.traceDecayRate = rate;
    }

    public void setMaxCausalDelay(int ticks) {
        this.maxCausalDelay = ticks;
    }

    // ============ Getters ============

    public TemporalBuffer getTemporalBuffer() {
        return temporalBuffer;
    }

    public int getTotalAssociationsLearned() {
        return totalAssociationsLearned;
    }

    public int getTotalPredictionsMade() {
        return totalPredictionsMade;
    }

    public double getPredictionAccuracy() {
        return totalPredictionsMade > 0 ? (double) correctPredictions / totalPredictionsMade : 0;
    }

    public Map<String, Double> getPredictionConfidence() {
        return predictionConfidence;
    }

    @Override
    public String toString() {
        return String.format("ConditionalReflexEngine[associations=%d, predictions=%d, accuracy=%.1f%%]",
                totalAssociationsLearned, totalPredictionsMade, getPredictionAccuracy() * 100);
    }
}
