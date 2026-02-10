package org.bedo.engine;

import org.bedo.core.Synapse;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 普莱斯进化引擎 - 基于普莱斯方程的突触进化
 * 
 * 普莱斯方程 (Price Equation):
 * Δz̄ = (1/w̄) * Cov(wᵢ, zᵢ) + (1/w̄) * E(wᵢ * Δzᵢ)
 * ↑ ↑
 * 选择项 (Selection) 传递项 (Transmission)
 * "优胜劣汰" "随机变异/探索"
 * 
 * 核心逻辑：
 * - 计算每个突触的适应度 (w) 与性状 (z=权重) 的协方差
 * - 协方差为正的突触被强化（对生存有贡献）
 * - 协方差为负的突触被削弱（浪费能量）
 * - 低于阈值的突触被修剪（自然淘汰）
 * - 传递项允许随机变异，保持探索性
 */
public class PriceEvolutionEngine {

    private final Random random = new Random();

    // 进化参数
    private double selectionStrength = 0.1; // 选择压力强度
    private double mutationRate = 0.02; // 变异率
    // 修剪阈值降低，避免过度剪枝导致学习失败
    private double pruningThreshold = 0.001; // 修剪阈值（原0.05太高）
    private double maxWeight = 2.0; // 权重上限

    // 统计信息
    private int generationCount = 0;
    private int totalPruned = 0;
    private double lastAvgFitness = 0;

    /**
     * 使用默认参数创建进化引擎
     */
    public PriceEvolutionEngine() {
    }

    /**
     * 创建进化引擎
     * 
     * @param selectionStrength 选择压力强度
     * @param mutationRate      变异率
     * @param pruningThreshold  修剪阈值
     */
    public PriceEvolutionEngine(double selectionStrength, double mutationRate, double pruningThreshold) {
        this.selectionStrength = selectionStrength;
        this.mutationRate = mutationRate;
        this.pruningThreshold = pruningThreshold;
    }

    /**
     * 执行一个世代的进化
     * 
     * @param synapsePool      突触池
     * @param survivalPressure 生存压力（0-1），影响选择强度
     */
    public EvolutionResult evolve(List<Synapse> synapsePool, double survivalPressure) {
        if (synapsePool == null || synapsePool.isEmpty()) {
            return new EvolutionResult(0, 0, 0, 0);
        }

        // 过滤掉已死亡的突触
        List<Synapse> aliveSynapses = new ArrayList<>();
        for (Synapse s : synapsePool) {
            if (!s.isDead()) {
                aliveSynapses.add(s);
            }
        }

        if (aliveSynapses.isEmpty()) {
            return new EvolutionResult(0, 0, 0, 0);
        }

        // 1. 计算平均适应度 w̄
        double avgFitness = 0;
        for (Synapse s : aliveSynapses) {
            avgFitness += s.getAccumulatedFitness();
        }
        avgFitness /= aliveSynapses.size();
        this.lastAvgFitness = avgFitness;

        // 避免除零
        double normFitness = Math.max(avgFitness, 0.01);

        // 2. 计算平均权重 z̄
        double avgWeight = 0;
        for (Synapse s : aliveSynapses) {
            avgWeight += s.getWeight();
        }
        avgWeight /= aliveSynapses.size();

        // 3. 应用普莱斯方程
        int strengthened = 0;
        int weakened = 0;
        int pruned = 0;

        // 根据生存压力调整选择强度
        double effectiveSelection = selectionStrength * (1 + survivalPressure);

        for (Synapse s : aliveSynapses) {
            double fitness = s.getAccumulatedFitness();
            double weight = s.getWeight();

            // 选择项 (Selection): Cov(w, z) / w̄
            // 简化计算：(fitness - avgFitness) * (weight) * selectionStrength
            double selectionDelta = (fitness - avgFitness) * effectiveSelection;

            // 传递项 (Transmission): 随机变异
            double mutationDelta = (random.nextDouble() - 0.5) * mutationRate;

            // 更新权重
            double newWeight = weight + selectionDelta + mutationDelta;

            // 应用权重约束
            newWeight = Math.max(0, Math.min(maxWeight, newWeight));
            s.setWeight(newWeight);

            // 统计
            if (selectionDelta > 0.001) {
                strengthened++;
            } else if (selectionDelta < -0.001) {
                weakened++;
            }

            // 4. 突触修剪：暂时禁用，专注验证学习机制
            // TODO: 恢复修剪时需要更合理的阈值和时机
            // if (newWeight < pruningThreshold) {
            // s.setDead(true);
            // pruned++;
            // }

            // 5. 重置本世代适应度数据
            s.resetGenerationData();
        }

        generationCount++;
        totalPruned += pruned;

        return new EvolutionResult(strengthened, weakened, pruned, avgFitness);
    }

    /**
     * 简化版进化（使用默认生存压力）
     */
    public EvolutionResult evolve(List<Synapse> synapsePool) {
        return evolve(synapsePool, 0.5);
    }

    /**
     * 设置进化参数
     */
    public void setParameters(double selectionStrength, double mutationRate, double pruningThreshold) {
        this.selectionStrength = selectionStrength;
        this.mutationRate = mutationRate;
        this.pruningThreshold = pruningThreshold;
    }

    // ============ Getters & Setters ============

    public int getGenerationCount() {
        return generationCount;
    }

    public int getTotalPruned() {
        return totalPruned;
    }

    public double getLastAvgFitness() {
        return lastAvgFitness;
    }

    public double getSelectionStrength() {
        return selectionStrength;
    }

    public void setSelectionStrength(double selectionStrength) {
        this.selectionStrength = selectionStrength;
    }

    public double getMutationRate() {
        return mutationRate;
    }

    public void setMutationRate(double mutationRate) {
        this.mutationRate = mutationRate;
    }

    public double getPruningThreshold() {
        return pruningThreshold;
    }

    public void setPruningThreshold(double pruningThreshold) {
        this.pruningThreshold = pruningThreshold;
    }

    @Override
    public String toString() {
        return String.format("PriceEvolutionEngine[gen=%d, pruned=%d, lastFitness=%.3f]",
                generationCount, totalPruned, lastAvgFitness);
    }

    /**
     * 进化结果记录
     */
    public static class EvolutionResult {
        public final int strengthened; // 被强化的突触数
        public final int weakened; // 被削弱的突触数
        public final int pruned; // 被修剪的突触数
        public final double avgFitness; // 平均适应度

        public EvolutionResult(int strengthened, int weakened, int pruned, double avgFitness) {
            this.strengthened = strengthened;
            this.weakened = weakened;
            this.pruned = pruned;
            this.avgFitness = avgFitness;
        }

        @Override
        public String toString() {
            return String.format("EvolutionResult[↑%d, ↓%d, ✂%d, avg=%.3f]",
                    strengthened, weakened, pruned, avgFitness);
        }
    }
}
