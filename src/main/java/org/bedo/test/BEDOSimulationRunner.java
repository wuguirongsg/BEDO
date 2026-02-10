package org.bedo.test;

import org.bedo.engine.BEDOSystem;
import org.bedo.engine.PriceEvolutionEngine;
import org.bedo.core.Synapse;

import java.util.*;

/**
 * BEDO 仿真运行器 - 因果演化实验
 * 
 * 这个测试将验证 BEDO 架构的核心能力：
 * 1. 信号 A (无风险) 的权重应逐渐衰减
 * 2. 信号 B (高风险) 的权重应逐渐增强
 * 3. 系统能否通过进化自动发现因果关系
 * 
 * 实验场景：
 * - 场景 A：普通咨询 -> 无事发生 -> 无奖励
 * - 场景 B：物流延迟 + 投诉 -> 退款发生 -> 给予奖励
 */
public class BEDOSimulationRunner {

    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("   BEDO 数字生物进化实验");
        System.out.println("   Bio-Evolved Digital Organism");
        System.out.println("========================================\n");

        runCausalEvolutionExperiment();
    }

    /**
     * 因果演化实验
     */
    public static void runCausalEvolutionExperiment() {
        // 创建 BEDO 系统
        // 4个感知神经元，6个关联神经元，2个决策神经元
        // 进化周期设为50（每50个tick进行一次进化）
        BEDOSystem system = new BEDOSystem(4, 6, 2, 50);

        System.out.println(">>> 实验开始：训练数字生物识别风险信号\n");
        System.out.println("信号定义:");
        System.out.println("  - 神经元0: 正常咨询 (A)");
        System.out.println("  - 神经元1: 物流延迟 (B)");
        System.out.println("  - 神经元2: 客户投诉 (C)");
        System.out.println("  - 神经元3: 其他噪声 (N)");
        System.out.println("\n目标: 系统应学会 B+C -> 风险预警\n");

        Random random = new Random(42);

        // 记录权重变化
        List<double[]> weightHistory = new ArrayList<>();

        // 运行5个世代
        int generationsToRun = 5;
        int ticksPerGeneration = 50;

        for (int gen = 0; gen < generationsToRun; gen++) {
            System.out.println("--- 世代 " + (gen + 1) + " ---");

            int correctPredictions = 0;
            int totalScenarios = 0;

            for (int task = 0; task < 10; task++) {
                // 随机生成场景
                boolean isRiskScenario = random.nextDouble() > 0.5;
                totalScenarios++;

                Map<Integer, Double> inputs = new HashMap<>();

                if (isRiskScenario) {
                    // 风险场景：物流延迟 + 投诉
                    inputs.put(1, 1.5); // 物流延迟
                    inputs.put(2, 1.5); // 客户投诉
                } else {
                    // 正常场景：普通咨询
                    inputs.put(0, 1.2); // 正常咨询
                    if (random.nextDouble() > 0.7) {
                        inputs.put(3, 0.8); // 偶尔有噪声
                    }
                }

                // 运行多个tick让信号回荡
                boolean triggered = false;
                for (int t = 0; t < 5; t++) {
                    Map<Integer, Double> tickInput = (t == 0) ? inputs : new HashMap<>();
                    triggered = system.tick(tickInput) || triggered;
                }

                // 给予反馈
                if (isRiskScenario && triggered) {
                    // 正确预警风险
                    system.reward(15.0);
                    correctPredictions++;
                } else if (!isRiskScenario && triggered) {
                    // 误报
                    system.punish(8.0);
                } else if (isRiskScenario && !triggered) {
                    // 漏报
                    system.punish(5.0);
                } else {
                    // 正确不报
                    system.reward(2.0);
                    correctPredictions++;
                }
            }

            // 记录关键权重
            double[] weights = recordKeyWeights(system);
            weightHistory.add(weights);

            System.out.printf("准确率: %d/%d (%.1f%%)%n",
                    correctPredictions, totalScenarios,
                    (correctPredictions * 100.0 / totalScenarios));
            System.out.printf("能量: %.2f, 权重 [A->*: %.3f, B->*: %.3f, C->*: %.3f]%n%n",
                    system.getMetabolism().getEnergy(),
                    weights[0], weights[1], weights[2]);
        }

        // 打印最终状态
        System.out.println("\n========================================");
        System.out.println("   实验结果");
        System.out.println("========================================");
        system.printStatus();

        // 分析进化趋势
        analyzeEvolution(weightHistory);

        // 验证学习效果
        System.out.println("\n>>> 验证阶段：测试学习效果");
        verifyLearning(system);
    }

    /**
     * 记录关键突触权重
     */
    private static double[] recordKeyWeights(BEDOSystem system) {
        double[] weights = new double[4];
        List<Synapse> allSynapses = system.getAllSynapses();

        // 计算从各感知神经元出发的平均权重
        double[] sums = new double[4];
        int[] counts = new int[4];

        for (Synapse s : allSynapses) {
            String sourceId = s.getSource().getId();
            if (sourceId.startsWith("Sensory_N")) {
                try {
                    int idx = Integer.parseInt(sourceId.replace("Sensory_N", ""));
                    if (idx >= 0 && idx < 4) {
                        sums[idx] += s.getWeight();
                        counts[idx]++;
                    }
                } catch (NumberFormatException e) {
                    // ignore
                }
            }
        }

        for (int i = 0; i < 4; i++) {
            weights[i] = counts[i] > 0 ? sums[i] / counts[i] : 0;
        }

        return weights;
    }

    /**
     * 分析进化趋势
     */
    private static void analyzeEvolution(List<double[]> history) {
        System.out.println("\n权重进化趋势:");
        System.out.println("世代\tA(咨询)\tB(延迟)\tC(投诉)\tN(噪声)");
        System.out.println("----\t------\t------\t------\t------");

        for (int i = 0; i < history.size(); i++) {
            double[] w = history.get(i);
            System.out.printf("%d\t%.3f\t%.3f\t%.3f\t%.3f%n",
                    i + 1, w[0], w[1], w[2], w.length > 3 ? w[3] : 0.0);
        }

        // 计算变化
        if (history.size() >= 2) {
            double[] first = history.get(0);
            double[] last = history.get(history.size() - 1);

            System.out.println("\n进化分析:");
            System.out.printf("  A(咨询): %.3f -> %.3f (%s)%n",
                    first[0], last[0], last[0] < first[0] ? "↓ 衰减" : "↑ 增强");
            System.out.printf("  B(延迟): %.3f -> %.3f (%s)%n",
                    first[1], last[1], last[1] > first[1] ? "↑ 增强" : "↓ 衰减");
            System.out.printf("  C(投诉): %.3f -> %.3f (%s)%n",
                    first[2], last[2], last[2] > first[2] ? "↑ 增强" : "↓ 衰减");
        }
    }

    /**
     * 验证学习效果
     */
    private static void verifyLearning(BEDOSystem system) {
        // 测试场景1：只有正常咨询
        System.out.println("\n测试1: 仅正常咨询信号");
        Map<Integer, Double> test1 = new HashMap<>();
        test1.put(0, 1.5);
        boolean result1 = runTestScenario(system, test1);
        System.out.println("  结果: " + (result1 ? "触发预警" : "无反应") +
                " (期望: 无反应) " + (!result1 ? "✓" : "✗"));

        // 测试场景2：物流延迟 + 投诉
        System.out.println("\n测试2: 物流延迟 + 投诉");
        Map<Integer, Double> test2 = new HashMap<>();
        test2.put(1, 1.5);
        test2.put(2, 1.5);
        boolean result2 = runTestScenario(system, test2);
        System.out.println("  结果: " + (result2 ? "触发预警" : "无反应") +
                " (期望: 触发预警) " + (result2 ? "✓" : "✗"));

        // 测试场景3：仅物流延迟
        System.out.println("\n测试3: 仅物流延迟");
        Map<Integer, Double> test3 = new HashMap<>();
        test3.put(1, 1.5);
        boolean result3 = runTestScenario(system, test3);
        System.out.println("  结果: " + (result3 ? "触发预警" : "无反应"));
    }

    /**
     * 运行测试场景
     */
    private static boolean runTestScenario(BEDOSystem system, Map<Integer, Double> inputs) {
        boolean triggered = false;
        for (int t = 0; t < 5; t++) {
            Map<Integer, Double> tickInput = (t == 0) ? inputs : new HashMap<>();
            triggered = system.tick(tickInput) || triggered;
        }
        return triggered;
    }
}
