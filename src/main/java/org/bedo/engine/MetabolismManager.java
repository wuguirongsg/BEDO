package org.bedo.engine;

/**
 * 代谢管理器 - 能量代谢系统
 * 
 * 模拟生物的能量代谢机制，产生"生存压力"驱动进化：
 * - 基础代谢消耗：系统运行的基本开销
 * - 脉冲成本：每次神经元放电消耗能量
 * - 生存奖励：正确预测获得能量补充
 * - 能量预算：控制系统的"饥饿感"
 * 
 * 核心逻辑：
 * 不产生价值的放电 = 浪费能量 = 生存压力 = 进化驱动
 */
public class MetabolismManager {

    // 能量池
    private double globalEnergyPool;
    private final double initialEnergy;

    // 成本参数
    private final double baseCost; // 每tick的基础代谢
    private final double spikeCost; // 每次脉冲的成本
    private final double synapseCost; // 每个活跃突触的维护成本

    // 阈值参数
    private final double criticalThreshold; // 能量危机阈值
    private final double healthyThreshold; // 健康能量阈值

    // 状态追踪
    private double totalConsumed = 0;
    private double totalRewarded = 0;
    private int tickCount = 0;

    /**
     * 使用默认参数创建代谢管理器
     * 参数优化：提高初始能量，降低消耗成本，让系统有足够时间学习
     */
    public MetabolismManager() {
        // 初始能量10000（原100），脉冲成本0.05（原0.5）
        this(10000.0, 0.001, 0.05, 0.0001);
    }

    /**
     * 创建代谢管理器
     * 
     * @param initialEnergy 初始能量
     * @param baseCost      基础代谢成本
     * @param spikeCost     脉冲成本
     * @param synapseCost   突触维护成本
     */
    public MetabolismManager(double initialEnergy, double baseCost, double spikeCost, double synapseCost) {
        this.initialEnergy = initialEnergy;
        this.globalEnergyPool = initialEnergy;
        this.baseCost = baseCost;
        this.spikeCost = spikeCost;
        this.synapseCost = synapseCost;
        this.criticalThreshold = initialEnergy * 0.1;
        this.healthyThreshold = initialEnergy * 0.6;
    }

    /**
     * 每 tick 的能量消耗
     * 
     * @param spikeCount         本tick的脉冲数量
     * @param activeSynapseCount 活跃突触数量
     */
    public void consume(int spikeCount, int activeSynapseCount) {
        double cost = baseCost +
                spikeCount * spikeCost +
                activeSynapseCount * synapseCost;

        globalEnergyPool -= cost;
        totalConsumed += cost;
        tickCount++;
    }

    /**
     * 简化版消耗（仅计算脉冲成本）
     */
    public void consume(int spikeCount) {
        double cost = baseCost + spikeCount * spikeCost;
        globalEnergyPool -= cost;
        totalConsumed += cost;
        tickCount++;
    }

    /**
     * 获得奖励（能量补充）
     * 
     * @param amount 奖励数量（可以为负数表示惩罚）
     */
    public void reward(double amount) {
        globalEnergyPool += amount;
        if (amount > 0) {
            totalRewarded += amount;
        } else {
            totalConsumed += Math.abs(amount);
        }
    }

    /**
     * 检查是否处于能量危机状态
     */
    public boolean isInCrisis() {
        return globalEnergyPool < criticalThreshold;
    }

    /**
     * 检查是否处于健康状态
     */
    public boolean isHealthy() {
        return globalEnergyPool >= healthyThreshold;
    }

    /**
     * 检查是否已"死亡"（能量耗尽）
     */
    public boolean isDead() {
        return globalEnergyPool <= 0;
    }

    /**
     * 获取能量水平百分比
     */
    public double getEnergyPercentage() {
        return (globalEnergyPool / initialEnergy) * 100;
    }

    /**
     * 获取能量效率（奖励/消耗比）
     */
    public double getEfficiency() {
        if (totalConsumed == 0)
            return 0;
        return totalRewarded / totalConsumed;
    }

    /**
     * 获取平均每 tick 的能量消耗
     */
    public double getAverageConsumptionPerTick() {
        if (tickCount == 0)
            return 0;
        return totalConsumed / tickCount;
    }

    /**
     * 获取生存压力指数（用于调节进化强度）
     * 能量越低，压力越大
     */
    public double getSurvivalPressure() {
        if (globalEnergyPool >= healthyThreshold) {
            return 0.1; // 低压力
        } else if (globalEnergyPool >= criticalThreshold) {
            // 压力随能量降低而增加
            double ratio = (healthyThreshold - globalEnergyPool) / (healthyThreshold - criticalThreshold);
            return 0.1 + ratio * 0.9;
        } else {
            return 1.0; // 最大压力
        }
    }

    /**
     * 重置代谢状态
     */
    public void reset() {
        this.globalEnergyPool = initialEnergy;
        this.totalConsumed = 0;
        this.totalRewarded = 0;
        this.tickCount = 0;
    }

    // ============ Getters ============

    public double getEnergy() {
        return globalEnergyPool;
    }

    public double getInitialEnergy() {
        return initialEnergy;
    }

    public double getTotalConsumed() {
        return totalConsumed;
    }

    public double getTotalRewarded() {
        return totalRewarded;
    }

    public int getTickCount() {
        return tickCount;
    }

    public double getCriticalThreshold() {
        return criticalThreshold;
    }

    public double getHealthyThreshold() {
        return healthyThreshold;
    }

    @Override
    public String toString() {
        return String.format("Metabolism[Energy=%.2f (%.1f%%), Consumed=%.2f, Rewarded=%.2f, Status=%s]",
                globalEnergyPool, getEnergyPercentage(),
                totalConsumed, totalRewarded,
                isDead() ? "DEAD" : (isInCrisis() ? "CRISIS" : (isHealthy() ? "HEALTHY" : "WARNING")));
    }
}
