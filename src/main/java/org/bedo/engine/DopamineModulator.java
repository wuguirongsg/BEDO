package org.bedo.engine;

import org.bedo.core.Synapse;

import java.util.List;

/**
 * 多巴胺调节器 - 奖励反馈系统
 * 
 * 模拟生物神经系统的多巴胺调节机制：
 * - 奖励信号：将资格迹转化为永久权重变化
 * - 惩罚信号：削弱刚刚活跃的路径
 * - 全局可塑性调节：控制学习窗口
 * 
 * 核心逻辑：
 * 多巴胺不直接产生快乐，它是一个"保存键"——
 * 将正在回荡的资格迹"固化"为长期记忆。
 */
public class DopamineModulator {

    // 调节参数
    private double rewardMultiplier = 0.1; // 奖励转化系数
    private double punishmentMultiplier = 0.05; // 惩罚转化系数

    // 统计信息
    private int rewardCount = 0;
    private int punishmentCount = 0;
    private double totalRewardAmount = 0;
    private double totalPunishmentAmount = 0;

    // 关联的代谢管理器
    private MetabolismManager metabolism;

    /**
     * 创建多巴胺调节器
     */
    public DopamineModulator() {
    }

    /**
     * 创建多巴胺调节器并关联代谢管理器
     */
    public DopamineModulator(MetabolismManager metabolism) {
        this.metabolism = metabolism;
    }

    /**
     * 发放奖励 - 强化刚刚活跃的所有路径
     * 
     * @param synapses 突触池
     * @param amount   奖励数量
     */
    public void giveReward(List<Synapse> synapses, double amount) {
        if (amount <= 0 || synapses == null)
            return;

        System.out.println(">>> [多巴胺喷洒] 发放奖励: " + amount);

        // 将奖励分配给有资格迹的突触
        for (Synapse s : synapses) {
            if (s.isDead())
                continue;

            double trace = s.getEligibilityTrace();
            if (trace > 0.01) {
                // 资格迹越强，获得的强化越多
                s.applyDopamineModulation(amount);
                s.clearTrace(); // 奖励后清除迹线，表示记忆已转为长期经验
            }
        }

        // 更新代谢能量
        if (metabolism != null) {
            metabolism.reward(amount);
        }

        rewardCount++;
        totalRewardAmount += amount;
    }

    /**
     * 发放惩罚 - 削弱刚刚活跃的路径
     * 
     * @param synapses 突触池
     * @param amount   惩罚数量
     */
    public void givePunishment(List<Synapse> synapses, double amount) {
        if (amount <= 0 || synapses == null)
            return;

        System.out.println(">>> [抑制信号] 发放惩罚: " + amount);

        // 对有资格迹的突触进行负向调节
        for (Synapse s : synapses) {
            if (s.isDead())
                continue;

            double trace = s.getEligibilityTrace();
            if (trace > 0.01) {
                s.applyDopamineModulation(-amount * punishmentMultiplier / rewardMultiplier);
            }
        }

        // 更新代谢能量（惩罚扣除能量）
        if (metabolism != null) {
            metabolism.reward(-amount);
        }

        punishmentCount++;
        totalPunishmentAmount += amount;
    }

    /**
     * 通用调节接口
     * 
     * @param synapses 突触池
     * @param signal   调节信号（正=奖励，负=惩罚）
     */
    public void modulate(List<Synapse> synapses, double signal) {
        if (signal > 0) {
            giveReward(synapses, signal);
        } else if (signal < 0) {
            givePunishment(synapses, Math.abs(signal));
        }
    }

    /**
     * 衰减所有突触的资格迹（每tick调用）
     */
    public void decayAllTraces(List<Synapse> synapses) {
        if (synapses == null)
            return;

        for (Synapse s : synapses) {
            if (!s.isDead()) {
                s.decayTrace();
            }
        }
    }

    /**
     * 清除所有资格迹
     */
    public void clearAllTraces(List<Synapse> synapses) {
        if (synapses == null)
            return;

        for (Synapse s : synapses) {
            s.clearTrace();
        }
    }

    /**
     * 设置关联的代谢管理器
     */
    public void setMetabolism(MetabolismManager metabolism) {
        this.metabolism = metabolism;
    }

    /**
     * 设置调节参数
     */
    public void setParameters(double rewardMultiplier, double punishmentMultiplier) {
        this.rewardMultiplier = rewardMultiplier;
        this.punishmentMultiplier = punishmentMultiplier;
    }

    /**
     * 重置统计信息
     */
    public void resetStats() {
        this.rewardCount = 0;
        this.punishmentCount = 0;
        this.totalRewardAmount = 0;
        this.totalPunishmentAmount = 0;
    }

    // ============ Getters ============

    public int getRewardCount() {
        return rewardCount;
    }

    public int getPunishmentCount() {
        return punishmentCount;
    }

    public double getTotalRewardAmount() {
        return totalRewardAmount;
    }

    public double getTotalPunishmentAmount() {
        return totalPunishmentAmount;
    }

    public double getRewardMultiplier() {
        return rewardMultiplier;
    }

    public double getPunishmentMultiplier() {
        return punishmentMultiplier;
    }

    @Override
    public String toString() {
        return String.format("DopamineModulator[rewards=%d (%.2f), punishments=%d (%.2f)]",
                rewardCount, totalRewardAmount, punishmentCount, totalPunishmentAmount);
    }
}
