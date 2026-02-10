package org.bedo.bridge;

import org.bedo.core.BrainRegion;
import org.bedo.engine.BEDOSystem;

/**
 * 边缘系统 - 情绪状态的生物模拟
 * 
 * 模拟大脑边缘系统的功能：
 * - 焦虑度追踪：累积的不确定性压力
 * - 满足度追踪：最近的奖励状态
 * - 唤醒阈值：决定何时需要"更高级的帮助"（调用 LLM）
 * 
 * 核心逻辑：
 * SNN 是"本能反应"，LLM 是"理性分析"
 * 边缘系统决定何时从本能切换到理性
 */
public class LimbicSystem {

    // 情绪状态
    private double anxietyLevel = 0.0; // 焦虑度 (0-1)
    private double satisfactionLevel = 0.5; // 满足度 (0-1)
    private double arousalLevel = 0.0; // 唤醒度 (0-1)

    // 调节参数
    private final double anxietyDecay = 0.95; // 焦虑衰减率
    private final double satisfactionDecay = 0.98; // 满足感衰减率
    private final double arousalThreshold = 0.7; // LLM 唤醒阈值

    // 关联的 BEDO 系统
    private BEDOSystem bedoSystem;

    // 状态追踪
    private int llmCallCount = 0;
    private long lastLLMCallTick = -1000;

    /**
     * 创建边缘系统
     */
    public LimbicSystem() {
    }

    /**
     * 创建关联到 BEDO 系统的边缘系统
     */
    public LimbicSystem(BEDOSystem bedoSystem) {
        this.bedoSystem = bedoSystem;
    }

    /**
     * 更新情绪状态（每 tick 调用）
     * 
     * @param executiveActivity 决策区活跃度
     * @param recentReward      最近是否有奖励
     * @param uncertainty       当前情境的不确定性
     */
    public void update(double executiveActivity, boolean recentReward, double uncertainty) {
        // 1. 更新焦虑度
        anxietyLevel = anxietyLevel * anxietyDecay + uncertainty * 0.1;
        if (executiveActivity > 0.5 && !recentReward) {
            // 高活跃但无奖励 = 焦虑增加
            anxietyLevel += 0.05;
        }
        anxietyLevel = Math.min(1.0, anxietyLevel);

        // 2. 更新满足度
        satisfactionLevel = satisfactionLevel * satisfactionDecay;
        if (recentReward) {
            satisfactionLevel += 0.2;
        }
        satisfactionLevel = Math.min(1.0, satisfactionLevel);

        // 3. 计算唤醒度
        // 高焦虑 + 低满足 = 高唤醒（需要更高级帮助）
        arousalLevel = anxietyLevel * (1 - satisfactionLevel);
    }

    /**
     * 简化版更新（只需传入不确定性）
     */
    public void update(double uncertainty) {
        if (bedoSystem != null) {
            double activity = bedoSystem.getExecutiveActivity();
            boolean reward = bedoSystem.getMetabolism().getEnergy() > bedoSystem.getMetabolism().getHealthyThreshold();
            update(activity, reward, uncertainty);
        } else {
            update(0.5, false, uncertainty);
        }
    }

    /**
     * 检查是否需要唤醒 LLM
     * 
     * @return true 如果应该调用 LLM 进行高级分析
     */
    public boolean shouldInvokeLLM() {
        // 基于唤醒度和冷却时间判断
        if (bedoSystem != null) {
            long currentTick = bedoSystem.getCurrentTick();
            // 冷却时间：至少间隔 100 tick
            if (currentTick - lastLLMCallTick < 100) {
                return false;
            }
        }

        return arousalLevel >= arousalThreshold;
    }

    /**
     * 记录 LLM 调用
     */
    public void recordLLMCall() {
        llmCallCount++;
        if (bedoSystem != null) {
            lastLLMCallTick = bedoSystem.getCurrentTick();
        }
        // LLM 调用后焦虑降低（得到了"理性帮助"）
        anxietyLevel *= 0.5;
    }

    /**
     * 接收外部刺激（突发事件）
     */
    public void receiveStimulus(double intensity, boolean isNegative) {
        if (isNegative) {
            anxietyLevel = Math.min(1.0, anxietyLevel + intensity * 0.3);
        } else {
            satisfactionLevel = Math.min(1.0, satisfactionLevel + intensity * 0.2);
        }
    }

    /**
     * 获取情绪状态描述（用于构建 LLM 上下文）
     */
    public String getEmotionalContext() {
        StringBuilder sb = new StringBuilder();
        sb.append("情绪状态: ");

        if (anxietyLevel > 0.7) {
            sb.append("高度焦虑, ");
        } else if (anxietyLevel > 0.4) {
            sb.append("轻度焦虑, ");
        } else {
            sb.append("平静, ");
        }

        if (satisfactionLevel > 0.7) {
            sb.append("很满足");
        } else if (satisfactionLevel > 0.3) {
            sb.append("一般");
        } else {
            sb.append("不满足");
        }

        return sb.toString();
    }

    /**
     * 重置情绪状态
     */
    public void reset() {
        anxietyLevel = 0.0;
        satisfactionLevel = 0.5;
        arousalLevel = 0.0;
    }

    // ============ Getters & Setters ============

    public double getAnxietyLevel() {
        return anxietyLevel;
    }

    public double getSatisfactionLevel() {
        return satisfactionLevel;
    }

    public double getArousalLevel() {
        return arousalLevel;
    }

    public double getArousalThreshold() {
        return arousalThreshold;
    }

    public int getLLMCallCount() {
        return llmCallCount;
    }

    public void setBedoSystem(BEDOSystem bedoSystem) {
        this.bedoSystem = bedoSystem;
    }

    @Override
    public String toString() {
        return String.format("LimbicSystem[anxiety=%.2f, satisfaction=%.2f, arousal=%.2f, llmCalls=%d]",
                anxietyLevel, satisfactionLevel, arousalLevel, llmCallCount);
    }
}
