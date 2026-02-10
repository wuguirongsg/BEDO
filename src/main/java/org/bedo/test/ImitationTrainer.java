package org.bedo.test;

import org.bedo.engine.BEDOSystem;
import org.bedo.engine.MirrorMechanism;

import java.util.*;

/**
 * 模仿能力训练器
 * 
 * 验证 BEDO 系统是否能够：
 * 1. 观察并记忆输入序列
 * 2. 在给定种子信号后回放相似的序列
 * 3. 通过奖惩进化出精确的模仿路径
 * 
 * 实验：节奏模仿
 * 教学一个简单的时间模式，看系统能否学会并重现。
 */
public class ImitationTrainer {

    private final BEDOSystem bedoSystem;
    private final MirrorMechanism mirrorMechanism;

    // 训练参数
    private int trainingEpochs = 10; // 训练轮次
    private int imitationSteps = 20; // 模仿步数
    private double successThreshold = 0.6; // 成功阈值

    public ImitationTrainer() {
        // 使用较小的网络便于观察
        // 感知区8个神经元，关联区16个，决策区4个
        this.bedoSystem = new BEDOSystem(8, 16, 4, 50);
        this.mirrorMechanism = new MirrorMechanism(bedoSystem);
    }

    /**
     * 运行节奏模仿实验
     * 
     * 教学序列：快-快-慢 (时间间隔 1-1-4)
     */
    public void runRhythmExperiment() {
        System.out.println("\n========================================");
        System.out.println("   节奏模仿实验");
        System.out.println("   Rhythm Imitation Experiment");
        System.out.println("========================================\n");

        // 创建教学序列："快-快-慢" 节奏
        // 间隔：1 tick, 1 tick, 4 ticks
        List<Map<Integer, Double>> teachingSequence = createRhythmSequence(
                new int[] { 0, 1, 1, 4 }, // 第0帧发脉冲，然后间隔1、1、4
                0 // 使用神经元0
        );

        System.out.println("教学节奏: 快-快-慢 (间隔 1-1-4)");
        System.out.println("序列长度: " + teachingSequence.size() + " 帧\n");

        // 多轮训练
        List<Double> accuracyHistory = new ArrayList<>();

        for (int epoch = 0; epoch < trainingEpochs; epoch++) {
            System.out.println("\n>>> 训练轮次 " + (epoch + 1) + "/" + trainingEpochs);

            double accuracy = mirrorMechanism.teachAndImitate(
                    teachingSequence,
                    imitationSteps);

            accuracyHistory.add(accuracy);

            // 让系统运行一些 tick 进行进化
            for (int i = 0; i < 20; i++) {
                bedoSystem.tick(new HashMap<>());
            }
        }

        // 打印训练结果
        printTrainingResults(accuracyHistory);
    }

    /**
     * 运行简单序列模仿实验
     * 
     * 教学序列：A -> B -> C (每个字母代表一个神经元)
     */
    public void runSequenceExperiment() {
        System.out.println("\n========================================");
        System.out.println("   序列模仿实验");
        System.out.println("   Sequence Imitation Experiment");
        System.out.println("========================================\n");

        // 创建教学序列：依次激活神经元 0, 1, 2
        List<Map<Integer, Double>> teachingSequence = new ArrayList<>();

        // 每个神经元激活一帧，间隔2帧
        for (int neuronIdx = 0; neuronIdx < 3; neuronIdx++) {
            // 激活帧
            Map<Integer, Double> activeFrame = new HashMap<>();
            activeFrame.put(neuronIdx, 2.0);
            teachingSequence.add(activeFrame);

            // 间隔帧
            teachingSequence.add(new HashMap<>());
            teachingSequence.add(new HashMap<>());
        }

        System.out.println("教学序列: 0 -> 1 -> 2 (每个激活1帧，间隔2帧)");
        System.out.println("序列长度: " + teachingSequence.size() + " 帧\n");

        // 多轮训练
        List<Double> accuracyHistory = new ArrayList<>();

        for (int epoch = 0; epoch < trainingEpochs; epoch++) {
            System.out.println("\n>>> 训练轮次 " + (epoch + 1) + "/" + trainingEpochs);

            double accuracy = mirrorMechanism.teachAndImitate(
                    teachingSequence,
                    teachingSequence.size() + 5);

            accuracyHistory.add(accuracy);

            // 让系统运行一些 tick 进行进化
            for (int i = 0; i < 30; i++) {
                bedoSystem.tick(new HashMap<>());
            }
        }

        // 打印训练结果
        printTrainingResults(accuracyHistory);
    }

    /**
     * 创建节奏序列
     * 
     * @param intervals   脉冲间隔数组（第一个元素为起始帧）
     * @param neuronIndex 使用的神经元索引
     * @return 输入序列
     */
    private List<Map<Integer, Double>> createRhythmSequence(int[] intervals, int neuronIndex) {
        List<Map<Integer, Double>> sequence = new ArrayList<>();
        int currentFrame = 0;

        for (int interval : intervals) {
            // 添加间隔帧（空帧）
            for (int i = 0; i < interval; i++) {
                sequence.add(new HashMap<>());
                currentFrame++;
            }

            // 添加激活帧
            Map<Integer, Double> activeFrame = new HashMap<>();
            activeFrame.put(neuronIndex, 2.0); // 注入电流
            sequence.add(activeFrame);
            currentFrame++;
        }

        return sequence;
    }

    /**
     * 打印训练结果
     */
    private void printTrainingResults(List<Double> accuracyHistory) {
        System.out.println("\n========================================");
        System.out.println("   训练结果");
        System.out.println("========================================\n");

        System.out.println("轮次    准确率");
        System.out.println("----  ------");

        for (int i = 0; i < accuracyHistory.size(); i++) {
            double accuracy = accuracyHistory.get(i);
            String bar = repeatChar('█', (int) (accuracy * 20));
            String status = accuracy >= successThreshold ? " ✓" : "";
            System.out.printf("%3d   %5.1f%% %s%s%n",
                    i + 1, accuracy * 100, bar, status);
        }

        // 计算平均准确率和最终准确率
        double avgAccuracy = accuracyHistory.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);

        double finalAccuracy = accuracyHistory.isEmpty()
                ? 0.0
                : accuracyHistory.get(accuracyHistory.size() - 1);

        System.out.println("\n最终准确率: " + String.format("%.1f%%", finalAccuracy * 100));
        System.out.println("平均准确率: " + String.format("%.1f%%", avgAccuracy * 100));

        if (finalAccuracy >= successThreshold) {
            System.out.println("\n✓ 模仿学习成功！系统已学会重现输入模式。");
        } else {
            System.out.println("\n✗ 需要更多训练或调整参数。");
        }
    }

    private String repeatChar(char c, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    // ============ 配置方法 ============

    public void setTrainingEpochs(int epochs) {
        this.trainingEpochs = epochs;
    }

    public void setImitationSteps(int steps) {
        this.imitationSteps = steps;
    }

    public void setSuccessThreshold(double threshold) {
        this.successThreshold = threshold;
    }

    // ============ Main ============

    public static void main(String[] args) {
        ImitationTrainer trainer = new ImitationTrainer();

        // 运行节奏模仿实验
        trainer.runRhythmExperiment();

        System.out.println("\n\n");

        // 运行序列模仿实验
        trainer.runSequenceExperiment();
    }
}
