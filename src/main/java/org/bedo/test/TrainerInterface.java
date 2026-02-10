package org.bedo.test;

import org.bedo.engine.BEDOSystem;
import org.bedo.gateway.SemanticEncoder;

import java.util.*;

/**
 * 训练接口 - 像训练宠物一样教 AI
 * 
 * 提供交互式的训练方式：
 * - 输入文本或信号
 * - 系统处理并产生反应
 * - 用户给予反馈（对/错）
 * - 系统通过多巴胺调节固化学习
 * 
 * 使用方式：
 * 1. 创建 TrainerInterface
 * 2. 调用 train() 方法输入内容和反馈
 * 3. 反复训练形成稳定的记忆路径
 */
public class TrainerInterface {

    private final BEDOSystem system;
    private int trainingCount = 0;
    private int successCount = 0;

    /**
     * 创建训练接口
     */
    public TrainerInterface() {
        this.system = new BEDOSystem(4, 8, 2, 100);
        System.out.println(">>> 训练接口已初始化");
        System.out.println("    可以开始教学了！\n");
    }

    /**
     * 使用现有系统创建训练接口
     */
    public TrainerInterface(BEDOSystem system) {
        this.system = system;
    }

    /**
     * 教学：输入文本内容并给予反馈
     * 
     * @param inputContent      输入内容（文本）
     * @param isCorrectBehavior 期望系统对此产生警觉吗？true=这是风险，系统应该警觉
     */
    public void train(String inputContent, boolean isCorrectBehavior) {
        trainingCount++;

        System.out.println("\n>>> 教学 #" + trainingCount + ": \"" + inputContent + "\"");
        System.out.println("    期望反应: " + (isCorrectBehavior ? "应该警觉(风险)" : "应该忽略(正常)"));

        // 1. 将文本转换为脉冲信号
        Map<Integer, Double> currents = SemanticEncoder.toCurrents(inputContent);
        System.out.println("    语义编码: " + currents);

        // 2. 让信号在大脑中回荡
        boolean triggered = false;
        for (int t = 0; t < 8; t++) {
            Map<Integer, Double> input = (t == 0) ? currents : new HashMap<>();
            triggered = system.tick(input) || triggered;
        }

        System.out.println("    系统反应: " + (triggered ? "触发警觉" : "保持平静"));

        // 3. 给予反馈
        boolean correct = (triggered == isCorrectBehavior);

        if (isCorrectBehavior && triggered) {
            // 正确警觉：给予奖励
            system.reward(15.0);
            System.out.println("    反馈: ✓ 正确！给予奖励 +15");
            successCount++;
        } else if (!isCorrectBehavior && !triggered) {
            // 正确忽略：给予小奖励
            system.reward(5.0);
            System.out.println("    反馈: ✓ 正确！给予奖励 +5");
            successCount++;
        } else if (isCorrectBehavior && !triggered) {
            // 漏报：给予惩罚
            system.punish(10.0);
            System.out.println("    反馈: ✗ 错误！应该警觉但没有，惩罚 -10");
        } else {
            // 误报：给予惩罚
            system.punish(8.0);
            System.out.println("    反馈: ✗ 错误！不该警觉却警觉了，惩罚 -8");
        }

        System.out.printf("    当前能量: %.2f, 累计成功率: %d/%d (%.1f%%)%n",
                system.getMetabolism().getEnergy(),
                successCount, trainingCount,
                (successCount * 100.0 / trainingCount));
    }

    /**
     * 使用原始信号进行训练
     */
    public void trainWithSignals(Map<Integer, Double> signals, boolean isRisk) {
        trainingCount++;

        System.out.println("\n>>> 信号训练 #" + trainingCount + ": " + signals);

        boolean triggered = false;
        for (int t = 0; t < 5; t++) {
            Map<Integer, Double> input = (t == 0) ? signals : new HashMap<>();
            triggered = system.tick(input) || triggered;
        }

        if ((isRisk && triggered) || (!isRisk && !triggered)) {
            system.reward(isRisk ? 15.0 : 5.0);
            successCount++;
            System.out.println("    ✓ 正确反应");
        } else {
            system.punish(10.0);
            System.out.println("    ✗ 错误反应");
        }
    }

    /**
     * 测试系统对某个输入的反应（不给予反馈）
     */
    public boolean test(String inputContent) {
        System.out.println("\n>>> 测试: \"" + inputContent + "\"");

        Map<Integer, Double> currents = SemanticEncoder.toCurrents(inputContent);

        boolean triggered = false;
        for (int t = 0; t < 5; t++) {
            Map<Integer, Double> input = (t == 0) ? currents : new HashMap<>();
            triggered = system.tick(input) || triggered;
        }

        System.out.println("    结果: " + (triggered ? "触发警觉" : "保持平静"));
        return triggered;
    }

    /**
     * 批量训练
     */
    public void batchTrain(List<TrainingExample> examples, int epochs) {
        System.out.println("\n>>> 开始批量训练: " + examples.size() + " 个样本, " + epochs + " 轮");

        for (int epoch = 0; epoch < epochs; epoch++) {
            System.out.println("\n--- 训练轮次 " + (epoch + 1) + " ---");
            Collections.shuffle(examples);

            for (TrainingExample example : examples) {
                train(example.content, example.isRisk);
            }
        }

        System.out.println("\n>>> 批量训练完成");
        printStats();
    }

    /**
     * 打印训练统计
     */
    public void printStats() {
        System.out.println("\n=== 训练统计 ===");
        System.out.printf("总训练次数: %d%n", trainingCount);
        System.out.printf("成功次数: %d%n", successCount);
        System.out.printf("成功率: %.1f%%%n", (successCount * 100.0 / Math.max(1, trainingCount)));
        system.printStatus();
    }

    /**
     * 获取系统
     */
    public BEDOSystem getSystem() {
        return system;
    }

    /**
     * 训练样本
     */
    public static class TrainingExample {
        public final String content;
        public final boolean isRisk;

        public TrainingExample(String content, boolean isRisk) {
            this.content = content;
            this.isRisk = isRisk;
        }
    }

    /**
     * 示例：如何使用训练接口
     */
    public static void main(String[] args) {
        TrainerInterface trainer = new TrainerInterface();

        // 准备训练数据
        List<TrainingExample> examples = Arrays.asList(
                // 风险样本
                new TrainingExample("我要投诉你们！", true),
                new TrainingExample("物流太慢了，我要退款", true),
                new TrainingExample("这是假货，我要找消协", true),
                new TrainingExample("再不发货我就差评", true),

                // 正常样本
                new TrainingExample("请问什么时候发货？", false),
                new TrainingExample("谢谢，收到了", false),
                new TrainingExample("商品很好，满意", false),
                new TrainingExample("请问有其他颜色吗？", false));

        // 批量训练3轮
        trainer.batchTrain(examples, 3);

        // 测试
        System.out.println("\n=== 测试阶段 ===");
        trainer.test("我非常不满意，要退货！");
        trainer.test("你好，请问发货了吗？");
        trainer.test("骗子！我要投诉！");
        trainer.test("好评，物流很快");
    }
}
