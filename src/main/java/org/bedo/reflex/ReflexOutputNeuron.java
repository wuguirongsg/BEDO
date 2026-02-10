package org.bedo.reflex;

import org.bedo.core.Neuron;

import java.util.LinkedList;

/**
 * 反射输出神经元 - 存储已学会的简单响应
 * 
 * 特点：
 * - 关联固定的输出标签（如 "BEDO"）
 * - 支持爆发检测（Bursting Detection）
 * - 快速响应阈值
 * 
 * 当该神经元在短时间内高频放电（爆发），表示输出确定性高
 */
public class ReflexOutputNeuron extends Neuron {

    // 关联的输出标签
    private final String outputLabel;

    // 爆发检测参数
    private final int burstWindowTicks; // 检测窗口（tick数）
    private final int burstThreshold; // 爆发阈值（窗口内脉冲数）

    // 近期脉冲时间记录
    private final LinkedList<Long> recentSpikes = new LinkedList<>();

    // 累积置信度
    private double confidence = 0.0;
    private static final double CONFIDENCE_DECAY = 0.9;

    /**
     * 创建反射输出神经元
     * 
     * @param id          神经元 ID
     * @param outputLabel 关联的输出（如 "BEDO"）
     */
    public ReflexOutputNeuron(String id, String outputLabel) {
        // 使用比普通神经元更低的阈值，更快响应
        super(id, 0.0, 0.8, 0.15, 2);
        this.outputLabel = outputLabel;
        this.burstWindowTicks = 10;
        this.burstThreshold = 3;
    }

    /**
     * 创建反射输出神经元（自定义参数）
     * 
     * @param id               神经元 ID
     * @param outputLabel      关联的输出
     * @param threshold        发放阈值
     * @param burstWindowTicks 爆发检测窗口
     * @param burstThreshold   爆发阈值
     */
    public ReflexOutputNeuron(String id, String outputLabel, double threshold,
            int burstWindowTicks, int burstThreshold) {
        super(id, 0.0, threshold, 0.15, 2);
        this.outputLabel = outputLabel;
        this.burstWindowTicks = burstWindowTicks;
        this.burstThreshold = burstThreshold;
    }

    /**
     * 处理动力学并更新爆发检测
     */
    @Override
    public boolean processDynamics(double inputCurrent, long currentTick) {
        boolean fired = super.processDynamics(inputCurrent, currentTick);

        // 记录脉冲时间
        if (fired) {
            recentSpikes.addLast(currentTick);
            // 积累置信度
            confidence = Math.min(1.0, confidence + 0.3);
        } else {
            // 自然衰减
            confidence *= CONFIDENCE_DECAY;
        }

        // 清理过期的脉冲记录
        while (!recentSpikes.isEmpty() &&
                currentTick - recentSpikes.peekFirst() > burstWindowTicks) {
            recentSpikes.pollFirst();
        }

        return fired;
    }

    /**
     * 检测是否处于爆发状态
     * 
     * @return true 如果在检测窗口内脉冲数超过阈值
     */
    public boolean isBursting() {
        return recentSpikes.size() >= burstThreshold;
    }

    /**
     * 获取输出置信度
     * 
     * 基于爆发状态和近期活跃度计算
     * 
     * @return 0.0-1.0 之间的置信度
     */
    public double getConfidence() {
        if (isBursting()) {
            // 爆发状态，置信度很高
            return Math.min(1.0, 0.7 + (recentSpikes.size() - burstThreshold) * 0.1);
        }
        return confidence;
    }

    /**
     * 获取关联的输出标签
     */
    public String getOutputLabel() {
        return outputLabel;
    }

    /**
     * 获取近期脉冲数量
     */
    public int getRecentSpikeCount() {
        return recentSpikes.size();
    }

    /**
     * 重置状态
     */
    @Override
    public void reset() {
        super.reset();
        recentSpikes.clear();
        confidence = 0.0;
    }

    @Override
    public String toString() {
        return String.format("ReflexOutputNeuron[%s: label='%s', confidence=%.2f, bursting=%b]",
                getId(), outputLabel, getConfidence(), isBursting());
    }
}
