package org.bedo.engine;

import org.bedo.memory.MemorySnapshot;
import org.bedo.memory.VectorStore;
import org.bedo.llm.SemanticEncoder;

import java.util.*;

/**
 * 记忆重播引擎 - SNN 的核心学习机制
 * 
 * 模拟大脑睡眠时的记忆巩固过程：
 * 1. 从向量记忆召回相关经验
 * 2. 将经验转换为神经激活模式
 * 3. 反复注入 SNN，触发 STDP
 * 4. 形成稳定的突触连接
 * 
 * 这让记忆从"存储"变成真正的"学习"
 */
public class MemoryReplayEngine {

    private final BEDOSystem snn;
    private final VectorStore vectorStore;
    private final SemanticEncoder semanticEncoder;

    // 重播参数
    private int replayIterations = 5; // 每次重播迭代次数
    private int snnTicksPerReplay = 3; // 每次迭代 SNN tick 次数
    private double replayReward = 2.0; // 重播后的强化奖励

    // 统计
    private int totalReplays = 0;
    private long lastReplayTime = 0;

    public MemoryReplayEngine(BEDOSystem snn, VectorStore vectorStore, SemanticEncoder semanticEncoder) {
        this.snn = snn;
        this.vectorStore = vectorStore;
        this.semanticEncoder = semanticEncoder;
    }

    /**
     * 重播与当前话题相关的记忆
     * 
     * @param topic 当前话题（用于检索相关记忆）
     * @return 重播的记忆数量
     */
    public int replayRelatedMemories(String topic) {
        if (vectorStore == null || semanticEncoder == null) {
            return 0;
        }

        try {
            // 1. 获取话题的语义向量
            float[] topicVector = semanticEncoder.getEmbedding(topic);

            // 2. 检索相关记忆
            List<MemorySnapshot> memories = vectorStore.searchNearest(topicVector, 0.5, 5);

            if (memories.isEmpty()) {
                System.out.println(">>> [记忆重播] 无相关记忆可重播");
                return 0;
            }

            System.out.println(">>> [记忆重播] 开始重播 " + memories.size() + " 条相关记忆...");

            // 3. 逐条重播
            for (MemorySnapshot memory : memories) {
                replayMemory(memory);
            }

            // 4. 统计
            totalReplays += memories.size();
            lastReplayTime = System.currentTimeMillis();

            System.out.println(">>> [记忆重播] 完成，共强化 " + memories.size() + " 条记忆");
            return memories.size();

        } catch (Exception e) {
            System.err.println(">>> [记忆重播] 失败: " + e.getMessage());
            return 0;
        }
    }

    /**
     * 重播单条记忆
     */
    private void replayMemory(MemorySnapshot memory) throws Exception {
        String content = memory.getContextKey();

        // 1. 将记忆内容编码为神经电流
        Map<Integer, Double> currents = semanticEncoder.encode(content);

        if (currents.isEmpty()) {
            return;
        }

        System.out.println(">>> [记忆重播] - " + content.substring(0, Math.min(30, content.length())) + "...");

        // 2. 反复注入 SNN，触发 STDP
        for (int iter = 0; iter < replayIterations; iter++) {
            // 第一次注入电流，后续让 SNN 自由运行
            if (iter == 0) {
                for (int tick = 0; tick < snnTicksPerReplay; tick++) {
                    snn.tick(tick == 0 ? currents : new HashMap<>());
                }
            } else {
                // 后续迭代只注入较弱的电流
                Map<Integer, Double> weakCurrents = new HashMap<>();
                for (Map.Entry<Integer, Double> entry : currents.entrySet()) {
                    weakCurrents.put(entry.getKey(), entry.getValue() * 0.5);
                }
                snn.tick(weakCurrents);
            }
        }

        // 3. 给予小额奖励，强化 STDP
        snn.reward(replayReward);
    }

    /**
     * 主动巩固：重播最近的高价值记忆
     * 用于空闲时的自主学习
     */
    public int consolidateRecentMemories() {
        try {
            // 获取最近的记忆
            List<MemorySnapshot> allMemories = vectorStore.getAll();
            if (allMemories == null || allMemories.isEmpty()) {
                return 0;
            }

            // 按强度排序，取前 5 条
            allMemories.sort((a, b) -> Double.compare(b.getStrength(), a.getStrength()));
            List<MemorySnapshot> topMemories = allMemories.subList(0, Math.min(5, allMemories.size()));

            System.out.println(">>> [记忆巩固] 开始巩固 " + topMemories.size() + " 条高价值记忆...");

            for (MemorySnapshot memory : topMemories) {
                replayMemory(memory);
            }

            totalReplays += topMemories.size();
            lastReplayTime = System.currentTimeMillis();

            return topMemories.size();

        } catch (Exception e) {
            System.err.println(">>> [记忆巩固] 失败: " + e.getMessage());
            return 0;
        }
    }

    /**
     * 学习新知识：将新内容编码并通过重播巩固
     * 
     * @param newKnowledge 新知识内容
     * @param importance   重要性（决定重播次数）
     */
    public void learnNewKnowledge(String newKnowledge, double importance) {
        try {
            // 1. 编码
            Map<Integer, Double> currents = semanticEncoder.encode(newKnowledge);

            // 2. 根据重要性决定重播次数
            int iterations = (int) (replayIterations * Math.max(1.0, importance));

            System.out.println(">>> [新知识学习] 正在学习: " +
                    newKnowledge.substring(0, Math.min(40, newKnowledge.length())) + "...");

            // 3. 强化学习
            for (int i = 0; i < iterations; i++) {
                snn.tick(currents);
                snn.tick(new HashMap<>()); // 让信号传播
            }

            // 4. 给予奖励
            snn.reward(replayReward * importance);

            System.out.println(">>> [新知识学习] 已巩固（迭代 " + iterations + " 次）");

        } catch (Exception e) {
            System.err.println(">>> [新知识学习] 失败: " + e.getMessage());
        }
    }

    // ============ 配置 ============

    public void setReplayIterations(int iterations) {
        this.replayIterations = iterations;
    }

    public void setReplayReward(double reward) {
        this.replayReward = reward;
    }

    // ============ 统计 ============

    public int getTotalReplays() {
        return totalReplays;
    }

    public long getLastReplayTime() {
        return lastReplayTime;
    }

    public String getStatusSummary() {
        long timeSinceLastReplay = System.currentTimeMillis() - lastReplayTime;
        String timeStr = lastReplayTime == 0 ? "从未" : (timeSinceLastReplay / 1000) + "秒前";
        return String.format("记忆重播[总计: %d, 上次: %s]", totalReplays, timeStr);
    }
}
