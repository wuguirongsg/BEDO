package org.bedo.memory;

import java.util.*;

/**
 * 记忆修剪管理器 - 清理过时和有害的记忆
 * 
 * 模拟大脑的遗忘机制：
 * - 被动衰减：长期不使用的记忆自然消退
 * - 主动剪枝：导致负面结果的记忆加速清除
 */
public class PruningManager {

    private final VectorStore vectorStore;

    // 遗忘参数
    private double decayRate = 0.99; // 每周期衰减 1%
    private double deathThreshold = 0.1; // 低于此值删除记忆
    private int negativeFeedbackLimit = 5; // 负反馈次数限制

    // 统计信息
    private int totalPruned = 0;
    private int totalDecayed = 0;

    public PruningManager(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * 执行定期维护 - 遗忘与反思
     */
    public void performMaintenance() {
        System.out.println(">>> [系统反思] 正在扫描陈旧记忆...");

        try {
            List<MemorySnapshot> allMemories = vectorStore.getAll();
            List<String> toDelete = new ArrayList<>();

            for (MemorySnapshot memory : allMemories) {
                // 1. 被动衰减：随时间流逝
                memory.decay(decayRate);
                totalDecayed++;

                // 2. 负反馈加速凋亡
                if (memory.getNegativeFeedbackCount() > negativeFeedbackLimit) {
                    memory.reduceStrength(0.5); // 额外衰减 50%
                    System.out.println(">>> [负反馈] 降级记忆: " + memory.getContextKey());
                }

                // 3. 判断是否应该删除
                if (memory.shouldBeDeleted(deathThreshold)) {
                    toDelete.add(memory.getId());
                }
            }

            // 4. 执行删除
            for (String id : toDelete) {
                vectorStore.delete(id);
                totalPruned++;
                System.out.println(">>> [凋亡] 已清理无效经验: " + id);
            }

            if (!toDelete.isEmpty()) {
                System.out.println(">>> [系统反思] 已清理 " + toDelete.size() + " 条陈旧记忆");
            }

        } catch (Exception e) {
            System.err.println(">>> [系统反思] 维护失败: " + e.getMessage());
        }
    }

    /**
     * 记录负反馈 - 当记忆导致错误决策时调用
     */
    public void recordNegativeFeedback(String contextKey) {
        try {
            MemorySnapshot memory = vectorStore.getByContextKey(contextKey);
            if (memory != null) {
                memory.recordNegativeFeedback();
                System.out.println(">>> [负反馈] 记录: " + contextKey);
            }
        } catch (Exception e) {
            System.err.println(">>> [负反馈] 记录失败: " + e.getMessage());
        }
    }

    /**
     * 强制清理特定记忆
     */
    public void forceForget(String contextKey) {
        try {
            MemorySnapshot memory = vectorStore.getByContextKey(contextKey);
            if (memory != null) {
                vectorStore.delete(memory.getId());
                totalPruned++;
                System.out.println(">>> [强制遗忘] 已删除: " + contextKey);
            }
        } catch (Exception e) {
            System.err.println(">>> [强制遗忘] 失败: " + e.getMessage());
        }
    }

    // ============ 配置方法 ============

    public void setDecayRate(double rate) {
        this.decayRate = rate;
    }

    public void setDeathThreshold(double threshold) {
        this.deathThreshold = threshold;
    }

    public void setNegativeFeedbackLimit(int limit) {
        this.negativeFeedbackLimit = limit;
    }

    // ============ 统计信息 ============

    public int getTotalPruned() {
        return totalPruned;
    }

    public int getTotalDecayed() {
        return totalDecayed;
    }
}
