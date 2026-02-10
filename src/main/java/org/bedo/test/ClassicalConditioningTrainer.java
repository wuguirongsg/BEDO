package org.bedo.test;

import org.bedo.core.RawSensoryEncoder;
import org.bedo.core.RawSensoryEncoder.SpikePattern;
import org.bedo.core.Synapse;
import org.bedo.core.TemporalBuffer;
import org.bedo.engine.BEDOSystem;
import org.bedo.engine.ConditionalReflexEngine;

import java.util.*;

/**
 * 经典条件反射训练器 - 验证真正的自主学习能力
 * 
 * 实验设计：
 * 1. 铃声-食物实验（巴甫洛夫实验复现）
 * 2. 风险信号学习实验（不使用硬编码关键词）
 * 
 * 关键验证点：
 * - 系统能否通过重复经验自己发现模式？
 * - 系统能否形成预测能力？
 * - 权重变化是否符合预期？
 */
public class ClassicalConditioningTrainer {

    // 核心组件
    private final BEDOSystem bedoSystem;
    private final RawSensoryEncoder encoder;
    private final ConditionalReflexEngine reflexEngine;

    // 实验统计
    private int trainingTrials = 0;
    private int correctPredictions = 0;
    private final List<double[]> weightHistory = new ArrayList<>();

    /**
     * 创建训练器
     */
    public ClassicalConditioningTrainer() {
        // 感知区神经元数量
        int sensoryNeuronCount = 64;

        // 创建 BEDO 系统
        this.bedoSystem = new BEDOSystem(sensoryNeuronCount, 32, 4, 100);

        // 创建原始感知编码器（使用与感知区相同的神经元数量）
        this.encoder = new RawSensoryEncoder(sensoryNeuronCount);
        encoder.preregisterCommonChinese();

        // 创建条件反射引擎
        this.reflexEngine = new ConditionalReflexEngine();
    }

    /**
     * 运行巴甫洛夫实验
     * 
     * 中性刺激：铃声（字符序列 "铃铃铃"）
     * 无条件刺激：食物（字符序列 "食物"）
     * 期望结果：铃声能预测食物的到来
     */
    public void runPavlovExperiment(int trials) {
        System.out.println("========================================");
        System.out.println("   巴甫洛夫条件反射实验");
        System.out.println("   Pavlovian Classical Conditioning");
        System.out.println("========================================\n");

        System.out.println("实验设计:");
        System.out.println("  中性刺激 (CS): 铃铃铃");
        System.out.println("  无条件刺激 (US): 食物");
        System.out.println("  延迟: 5 ticks");
        System.out.println("  训练次数: " + trials);
        System.out.println();

        // 记录初始权重
        recordWeights();

        // 训练阶段
        System.out.println(">>> 训练阶段");
        for (int trial = 0; trial < trials; trial++) {
            trainPavlovTrial(trial);
            trainingTrials++;

            // 每10次记录一次权重
            if ((trial + 1) % 10 == 0) {
                recordWeights();
                System.out.printf("  Trial %d/%d 完成%n", trial + 1, trials);
            }
        }

        // 测试阶段
        System.out.println("\n>>> 测试阶段 (只给铃声，不给食物)");
        testPavlovResponse();

        // 分析结果
        analyzeResults();
    }

    /**
     * 单次巴甫洛夫训练
     */
    private void trainPavlovTrial(int trialNum) {
        // 1. 铃声刺激
        String bellSignal = "铃铃铃";
        SpikePattern bellPattern = encoder.encode(bellSignal);

        // 输入铃声信号（使用 encodeToRange 确保索引在感知区范围内）
        int sensorySize = bedoSystem.getSensoryRegion().getNeuronCount();
        Map<Integer, Double> bellCurrents = encoder.encodeToRange(bellSignal, sensorySize);
        for (int t = 0; t < 3; t++) { // 持续3个tick
            bedoSystem.tick(bellCurrents);
            reflexEngine.tick();
        }

        // 记录铃声事件
        reflexEngine.onStimulusReceived("bell", bellPattern.getAllActiveNeurons(),
                bedoSystem.getAllSynapses());

        // 2. 延迟5个tick
        for (int t = 0; t < 5; t++) {
            bedoSystem.tick(new HashMap<>());
            reflexEngine.tick();
        }

        // 3. 食物刺激 + 奖励
        String foodSignal = "食物";
        SpikePattern foodPattern = encoder.encode(foodSignal);

        for (int t = 0; t < 2; t++) {
            Map<Integer, Double> currents = encoder.encodeToRange(foodSignal, sensorySize);
            bedoSystem.tick(currents);
            reflexEngine.tick();
        }

        // 给予无条件奖励（食物天然带来快乐）
        reflexEngine.onOutcomeOccurred("food", 10.0, bedoSystem.getAllSynapses());
        bedoSystem.reward(10.0);
    }

    /**
     * 测试巴甫洛夫响应
     */
    private void testPavlovResponse() {
        // 只给铃声，不给食物
        String bellSignal = "铃铃铃";
        SpikePattern bellPattern = encoder.encode(bellSignal);

        // 输入铃声
        int sensorySize = bedoSystem.getSensoryRegion().getNeuronCount();
        boolean triggered = false;
        for (int t = 0; t < 3; t++) {
            Map<Integer, Double> currents = encoder.encodeToRange(bellSignal, sensorySize);
            triggered = bedoSystem.tick(currents) || triggered;
            reflexEngine.tick();
        }

        // 运行几个额外的tick观察反应
        for (int t = 0; t < 10; t++) {
            triggered = bedoSystem.tick(new HashMap<>()) || triggered;
            reflexEngine.tick();
        }

        if (triggered) {
            System.out.println("  结果: 系统对铃声产生了反应！(条件反射形成) ✓");
            correctPredictions++;
        } else {
            System.out.println("  结果: 系统对铃声无反应 (需要更多训练)");
        }
    }

    /**
     * 运行风险信号学习实验
     * 
     * 不使用硬编码关键词！让系统自己发现模式。
     */
    public void runRiskLearningExperiment(int trials) {
        System.out.println("\n========================================");
        System.out.println("   风险信号自主学习实验");
        System.out.println("   Risk Signal Self-Learning");
        System.out.println("========================================\n");

        System.out.println("实验设计:");
        System.out.println("  风险信号: 各种投诉相关文本");
        System.out.println("  正常信号: 各种咨询相关文本");
        System.out.println("  延迟: 10 ticks");
        System.out.println("  训练次数: " + trials);
        System.out.println("  注意: 系统不知道什么是'投诉'，需要自己学习\n");

        // 风险文本样本（系统不知道这些是风险，只是原始字符）
        String[] riskTexts = {
                "我要投诉你们",
                "太差了要退款",
                "假货骗子",
                "不满意投诉",
                "差评退货"
        };

        // 正常文本样本
        String[] normalTexts = {
                "请问发货了吗",
                "什么时候到货",
                "咨询一下价格",
                "这个怎么用",
                "谢谢服务好"
        };

        Random random = new Random(42);

        System.out.println(">>> 训练阶段");
        for (int trial = 0; trial < trials; trial++) {
            boolean isRisk = random.nextBoolean();
            String text = isRisk ? riskTexts[random.nextInt(riskTexts.length)]
                    : normalTexts[random.nextInt(normalTexts.length)];

            // 输入文本（使用 encodeToRange 确保索引在感知区范围内）
            int sensorySize = bedoSystem.getSensoryRegion().getNeuronCount();
            Map<Integer, Double> currents = encoder.encodeToRange(text, sensorySize);
            for (int t = 0; t < 3; t++) { // 持续3个tick
                bedoSystem.tick(currents);
                reflexEngine.tick();
            }

            // 记录刺激（使用映射后的神经元集合）
            Set<Integer> activeNeurons = currents.keySet().stream()
                    .collect(java.util.stream.Collectors.toSet());
            reflexEngine.onStimulusReceived(
                    isRisk ? "risk_text" : "normal_text",
                    activeNeurons,
                    bedoSystem.getAllSynapses());

            // 延迟
            for (int t = 0; t < 10; t++) {
                bedoSystem.tick(new HashMap<>());
                reflexEngine.tick();
            }

            // 结果反馈：
            // 风险文本 → 正奖励（强化"风险→触发"的关联）
            // 正常文本 → 负奖励（抑制"正常→触发"的关联，避免误报）
            if (isRisk) {
                // 风险文本应该触发预警，所以用正奖励强化这个关联
                reflexEngine.onOutcomeOccurred("trigger_outcome", 5.0, bedoSystem.getAllSynapses());
                bedoSystem.reward(3.0);
            } else {
                // 正常文本不应该触发预警，用较强的负奖励抑制误触发
                reflexEngine.onOutcomeOccurred("no_trigger_outcome", -5.0, bedoSystem.getAllSynapses());
                bedoSystem.punish(3.0);
            }

            if ((trial + 1) % 20 == 0) {
                System.out.printf("  Trial %d/%d 完成%n", trial + 1, trials);
            }
        }

        // 测试阶段
        System.out.println("\n>>> 测试阶段");
        testRiskPrediction();
    }

    /**
     * 测试风险预测能力
     */
    private void testRiskPrediction() {
        String[] testCases = {
                "我要投诉", // 风险
                "请问价格", // 正常
                "骗子退款", // 风险
                "发货时间" // 正常
        };
        boolean[] expected = { true, false, true, false };

        int correct = 0;
        for (int i = 0; i < testCases.length; i++) {
            String text = testCases[i];
            boolean expectRisk = expected[i];

            // 用原始编码输入
            int sensorySize = bedoSystem.getSensoryRegion().getNeuronCount();
            Map<Integer, Double> currents = encoder.encodeToRange(text, sensorySize);
            boolean triggered = false;

            for (int t = 0; t < 3; t++) {
                triggered = bedoSystem.tick(currents) || triggered;
            }

            // 运行几个额外tick
            for (int t = 0; t < 5; t++) {
                triggered = bedoSystem.tick(new HashMap<>()) || triggered;
            }

            String result = triggered ? "预警" : "正常";
            String expectResult = expectRisk ? "预警" : "正常";
            boolean isCorrect = (triggered == expectRisk);

            System.out.printf("  \"%s\" -> %s (期望: %s) %s%n",
                    text, result, expectResult, isCorrect ? "✓" : "✗");

            if (isCorrect)
                correct++;
        }

        System.out.printf("\n准确率: %d/%d (%.1f%%)%n",
                correct, testCases.length,
                correct * 100.0 / testCases.length);
    }

    /**
     * 记录当前权重
     */
    private void recordWeights() {
        List<Synapse> synapses = bedoSystem.getAllSynapses();
        double sumWeight = 0;
        double maxWeight = 0;
        int activeCount = 0;

        for (Synapse s : synapses) {
            if (!s.isDead()) {
                sumWeight += s.getWeight();
                maxWeight = Math.max(maxWeight, s.getWeight());
                if (s.getWeight() > 0.1)
                    activeCount++;
            }
        }

        double avgWeight = synapses.isEmpty() ? 0 : sumWeight / synapses.size();
        weightHistory.add(new double[] { avgWeight, maxWeight, activeCount });
    }

    /**
     * 分析实验结果
     */
    private void analyzeResults() {
        System.out.println("\n>>> 权重进化分析");
        System.out.println("阶段\t平均权重\t最大权重\t活跃突触");
        System.out.println("----\t------\t------\t------");

        for (int i = 0; i < weightHistory.size(); i++) {
            double[] w = weightHistory.get(i);
            String phase = i == 0 ? "初始" : "Trial " + (i * 10);
            System.out.printf("%s\t%.4f\t%.4f\t%.0f%n",
                    phase, w[0], w[1], w[2]);
        }

        // 检查是否有学习发生
        if (weightHistory.size() >= 2) {
            double[] first = weightHistory.get(0);
            double[] last = weightHistory.get(weightHistory.size() - 1);

            if (last[1] > first[1] * 1.5) {
                System.out.println("\n结论: 检测到显著的权重增强，学习正在发生！✓");
            } else if (last[1] < first[1] * 0.5) {
                System.out.println("\n结论: 检测到显著的权重衰减，可能需要调整参数。");
            } else {
                System.out.println("\n结论: 权重变化平稳，可能需要更多训练。");
            }
        }

        // 打印系统状态
        System.out.println("\n>>> 系统最终状态");
        bedoSystem.printStatus();
        System.out.println(reflexEngine);
    }

    /**
     * 主入口
     */
    public static void main(String[] args) {
        ClassicalConditioningTrainer trainer = new ClassicalConditioningTrainer();

        // 运行巴甫洛夫实验
        trainer.runPavlovExperiment(50);

        // 运行风险学习实验
        trainer.runRiskLearningExperiment(100);
    }
}
