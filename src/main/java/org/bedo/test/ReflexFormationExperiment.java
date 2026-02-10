package org.bedo.test;

import org.bedo.core.RawSensoryEncoder;
import org.bedo.core.Synapse;
import org.bedo.reflex.ReflexManager;
import org.bedo.reflex.ReflexResult;
import org.bedo.reflex.ReflexOutputNeuron;

import java.util.*;

/**
 * 反射形成实验 - 验证"潜意识"能力的最小化验证
 * 
 * 实验目标：
 * 证明 BEDO 能够通过重复学习，形成不需要 LLM 就能直接响应的反射路径
 * 
 * 实验设计：
 * 1. 教学阶段：输入 "Name?" → 期望输出 "BEDO"（模拟 LLM 回复）→ 强化突触
 * 2. 强化阶段：重复 N 次，观察权重变化
 * 3. 测试阶段：断开 LLM → 输入 "Name?" → 观察 SNN 是否能独立输出 "BEDO"
 */
public class ReflexFormationExperiment {

    private final ReflexManager reflexManager;
    private final RawSensoryEncoder encoder;

    // 实验参数
    private final int trainTrials;
    private final double rewardAmount;

    // 统计信息
    private final List<double[]> weightHistory = new ArrayList<>();

    public ReflexFormationExperiment() {
        this(20, 5.0);
    }

    public ReflexFormationExperiment(int trainTrials, double rewardAmount) {
        this.trainTrials = trainTrials;
        this.rewardAmount = rewardAmount;
        this.reflexManager = new ReflexManager();
        this.encoder = new RawSensoryEncoder(64);
        reflexManager.setEncoder(encoder);
    }

    /**
     * 运行名字记忆实验
     */
    public void runNameMemoryExperiment() {
        System.out.println("========================================");
        System.out.println("   反射形成实验 - 名字记忆");
        System.out.println("   Reflex Formation Experiment");
        System.out.println("========================================\n");

        System.out.println("实验设计:");
        System.out.println("  输入: \"Name?\"");
        System.out.println("  期望输出: \"BEDO\"");
        System.out.println("  训练次数: " + trainTrials);
        System.out.println("  奖励值: " + rewardAmount);
        System.out.println();

        // 记录初始状态
        recordWeights();

        // 阶段1：教学
        System.out.println(">>> 阶段1：教学 (模拟 LLM 回复)");
        System.out.println("    建立 \"Name?\" -> \"BEDO\" 的突触连接\n");

        reflexManager.teach("Name?", "BEDO");
        recordWeights();

        // 阶段2：强化训练
        System.out.println(">>> 阶段2：强化训练");
        System.out.println("    重复刺激 + 奖励，强化突触连接\n");

        for (int trial = 0; trial < trainTrials; trial++) {
            long tick = trial * 10;

            // 1. 输入刺激
            ReflexResult result = reflexManager.tryReflex("Name?", tick);

            // 2. 模拟 LLM 回复正确答案（在真实场景中，这是 LLM 的回复）
            // 3. 给予奖励强化
            reflexManager.reinforce(rewardAmount);

            // 4. 运行若干 tick 让系统稳定
            for (int t = 0; t < 5; t++) {
                reflexManager.tick();
            }

            // 记录权重
            if ((trial + 1) % 5 == 0) {
                recordWeights();
                System.out.printf("  Trial %d/%d: 置信度=%.2f %s%n",
                        trial + 1, trainTrials,
                        result.getConfidence(),
                        result.isConfident() ? "✓" : "");
            }
        }

        // 打印权重变化
        printWeightEvolution();

        // 阶段3：测试（断开 LLM）
        System.out.println("\n>>> 阶段3：测试 (LLM 已断开)");
        System.out.println("    验证 SNN 能否独立输出 \"BEDO\"\n");

        reflexManager.setLLMEnabled(false);

        // 多次测试
        int successCount = 0;
        int testTrials = 5;

        for (int test = 0; test < testTrials; test++) {
            long tick = (trainTrials + test) * 10;
            ReflexResult result = reflexManager.tryReflex("Name?", tick);

            boolean success = result.isConfident() && "BEDO".equals(result.getOutput());
            if (success)
                successCount++;

            System.out.printf("  测试 %d: 输入=\"Name?\" -> 输出=\"%s\" 置信度=%.2f %s%n",
                    test + 1,
                    result.getOutput() != null ? result.getOutput() : "(无)",
                    result.getConfidence(),
                    success ? "✓ 成功" : "✗ 失败");

            // 运行几个 tick
            for (int t = 0; t < 3; t++) {
                reflexManager.tick();
            }
        }

        // 最终结果
        printFinalResult(successCount, testTrials);
    }

    /**
     * 运行简单问答实验（多个模式）
     */
    public void runMultiPatternExperiment() {
        System.out.println("\n========================================");
        System.out.println("   多模式反射实验");
        System.out.println("   Multi-Pattern Reflex Experiment");
        System.out.println("========================================\n");

        // 定义多个问答对
        String[][] patterns = {
                { "Name?", "BEDO" },
                { "1+1?", "2" },
                { "Hello", "Hi" },
                { "你好", "您好" }
        };

        System.out.println("教学模式:");
        for (String[] p : patterns) {
            System.out.printf("  \"%s\" -> \"%s\"%n", p[0], p[1]);
        }
        System.out.println();

        // 教学阶段
        System.out.println(">>> 教学阶段");
        for (String[] pattern : patterns) {
            reflexManager.teach(pattern[0], pattern[1]);
        }

        // 强化训练
        System.out.println("\n>>> 强化训练 (" + trainTrials + " 轮)");
        for (int trial = 0; trial < trainTrials; trial++) {
            for (String[] pattern : patterns) {
                long tick = trial * 10;
                reflexManager.tryReflex(pattern[0], tick);
                reflexManager.reinforce(rewardAmount);
                reflexManager.tick();
            }

            if ((trial + 1) % 10 == 0) {
                System.out.printf("  Trial %d/%d 完成%n", trial + 1, trainTrials);
            }
        }

        // 测试
        System.out.println("\n>>> 测试阶段 (LLM 已断开)");
        reflexManager.setLLMEnabled(false);

        int correct = 0;
        for (String[] pattern : patterns) {
            long tick = trainTrials * 10;
            ReflexResult result = reflexManager.tryReflex(pattern[0], tick);

            boolean success = result.isConfident() &&
                    pattern[1].equals(result.getOutput());
            if (success)
                correct++;

            System.out.printf("  \"%s\" -> \"%s\" (期望: \"%s\") %s%n",
                    pattern[0],
                    result.getOutput() != null ? result.getOutput() : "(无)",
                    pattern[1],
                    success ? "✓" : "✗");
        }

        System.out.printf("\n准确率: %d/%d (%.1f%%)%n",
                correct, patterns.length,
                correct * 100.0 / patterns.length);
    }

    /**
     * 记录当前权重
     */
    private void recordWeights() {
        List<Synapse> synapses = reflexManager.getReflexSynapses();
        double sumWeight = 0;
        double maxWeight = 0;
        double sumTrace = 0;

        for (Synapse s : synapses) {
            if (!s.isDead()) {
                sumWeight += s.getWeight();
                maxWeight = Math.max(maxWeight, s.getWeight());
                sumTrace += s.getEligibilityTrace();
            }
        }

        int count = synapses.size();
        double avgWeight = count > 0 ? sumWeight / count : 0;
        weightHistory.add(new double[] { avgWeight, maxWeight, sumTrace });
    }

    /**
     * 打印权重进化
     */
    private void printWeightEvolution() {
        System.out.println("\n>>> 权重进化分析");
        System.out.println("阶段\t\t平均权重\t最大权重\t资格迹和");
        System.out.println("----\t\t------\t------\t------");

        String[] labels = { "初始", "教学后" };
        for (int i = 0; i < weightHistory.size(); i++) {
            double[] w = weightHistory.get(i);
            String label = i < labels.length ? labels[i] : "Trial " + ((i - 1) * 5);
            System.out.printf("%s\t\t%.4f\t%.4f\t%.4f%n",
                    label, w[0], w[1], w[2]);
        }
    }

    /**
     * 打印最终结果
     */
    private void printFinalResult(int successCount, int testTrials) {
        System.out.println("\n========================================");
        System.out.println("            实验结果");
        System.out.println("========================================");

        double successRate = successCount * 100.0 / testTrials;
        System.out.printf("反射成功率: %d/%d (%.1f%%)%n",
                successCount, testTrials, successRate);

        if (successRate >= 80) {
            System.out.println("\n结论: 反射形成成功！✓");
            System.out.println("      系统已学会直接响应，无需 LLM 介入。");
        } else if (successRate >= 50) {
            System.out.println("\n结论: 反射正在形成...");
            System.out.println("      建议增加训练次数或调整奖励参数。");
        } else {
            System.out.println("\n结论: 反射尚未形成");
            System.out.println("      需要更多训练或调整学习参数。");
        }

        // 打印详细状态
        reflexManager.printSynapseStatus();
        reflexManager.printOutputStatus();

        System.out.println("\n" + reflexManager);
    }

    /**
     * 主入口
     */
    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║     BEDO 潜意识反射系统验证实验          ║");
        System.out.println("║     Subconscious Reflex Validation       ║");
        System.out.println("╚══════════════════════════════════════════╝\n");

        // 实验1：名字记忆
        ReflexFormationExperiment exp1 = new ReflexFormationExperiment(30, 8.0);
        exp1.runNameMemoryExperiment();

        System.out.println("\n" + "=".repeat(50) + "\n");

        // 实验2：多模式
        ReflexFormationExperiment exp2 = new ReflexFormationExperiment(40, 6.0);
        exp2.runMultiPatternExperiment();

        System.out.println("\n实验完成！");
    }
}
