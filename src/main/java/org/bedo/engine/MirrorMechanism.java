package org.bedo.engine;

import org.bedo.core.BrainRegion;
import org.bedo.core.SequenceMemory;
import org.bedo.core.SequenceMemory.SpikeFrame;
import org.bedo.core.Synapse;

import java.util.*;

/**
 * 镜像机制 - 模仿学习的核心
 * 
 * 模拟镜像神经元：
 * - 观察模式：看到动作时，执行区也同步放电（"看=做"）
 * - 模仿模式：从种子信号开始，让网络自由回放学到的序列
 * 
 * 生物学原理：
 * 镜像神经元在观察他人动作时会放电，就像自己在执行一样。
 * 这种机制让模仿学习成为可能：通过观察，大脑"预演"了动作执行。
 */
public class MirrorMechanism {

    /**
     * 工作模式
     */
    public enum Mode {
        IDLE, // 空闲
        OBSERVE, // 观察（学习）
        IMITATE // 模仿（回放）
    }

    // 当前模式
    private Mode currentMode = Mode.IDLE;

    // 序列记忆
    private final SequenceMemory memory;

    // 关联的 BEDO 系统
    private final BEDOSystem system;

    // 模仿输出缓冲
    private final List<Set<Integer>> imitationOutput = new ArrayList<>();

    // 镜像学习参数
    private double mirrorSyncStrength = 2.0; // 观察时执行区同步的强度
    private double imprintingDopamine = 10.0; // 印刻时的多巴胺浓度

    /**
     * 创建镜像机制
     */
    public MirrorMechanism(BEDOSystem system) {
        this.system = system;
        this.memory = new SequenceMemory();
    }

    /**
     * 进入观察模式
     * 
     * 在此模式下：
     * - 输入会被记录
     * - 执行区会被强制同步放电
     * - 高多巴胺加速权重固化
     */
    public void enterObserveMode() {
        currentMode = Mode.OBSERVE;
        memory.startRecording(system.getCurrentTick());
        System.out.println(">>> 镜像机制：进入观察模式（学习中）");
    }

    /**
     * 退出观察模式
     */
    public void exitObserveMode() {
        if (currentMode == Mode.OBSERVE) {
            memory.stopRecording();
            currentMode = Mode.IDLE;
            System.out.println(">>> 镜像机制：退出观察模式");
        }
    }

    /**
     * 观察并学习一帧
     * 
     * @param sensoryInput 感知层输入（激活的神经元索引 -> 电流值）
     */
    public void observe(Map<Integer, Double> sensoryInput) {
        if (currentMode != Mode.OBSERVE) {
            System.out.println("警告：不在观察模式，忽略观察请求");
            return;
        }

        // 1. 提取激活的神经元
        Set<Integer> activeNeurons = sensoryInput.keySet();

        // 2. 记录到序列记忆
        memory.recordFrame(system.getCurrentTick(), activeNeurons);

        // 3. 正常处理感知输入
        system.tick(sensoryInput);

        // 4. 镜像同步：将相同的激活模式注入执行区
        mirrorSyncToExecutive(activeNeurons);

        // 5. 高多巴胺促进权重固化
        if (!activeNeurons.isEmpty()) {
            system.reward(imprintingDopamine);
        }
    }

    /**
     * 镜像同步到执行区
     * 
     * 将感知区的激活模式复制到执行区
     */
    private void mirrorSyncToExecutive(Set<Integer> activeNeurons) {
        BrainRegion executive = system.getExecutiveRegion();
        int execNeuronCount = executive.getNeuronCount();

        // 将感知神经元的激活映射到执行区
        // 使用模运算确保索引在执行区范围内
        for (int sensoryIdx : activeNeurons) {
            int execIdx = sensoryIdx % execNeuronCount;
            executive.injectCurrent(execIdx, mirrorSyncStrength);
        }
    }

    /**
     * 进入模仿模式
     */
    public void enterImitateMode() {
        currentMode = Mode.IMITATE;
        memory.resetReplay();
        imitationOutput.clear();
        System.out.println(">>> 镜像机制：进入模仿模式（回放中）");
    }

    /**
     * 执行模仿回放
     * 
     * @param seed  种子信号（起始激活模式）
     * @param steps 回放步数
     * @return 模仿输出序列
     */
    public List<Set<Integer>> imitate(Set<Integer> seed, int steps) {
        if (currentMode != Mode.IMITATE) {
            enterImitateMode();
        }

        imitationOutput.clear();

        // 1. 注入种子信号
        Map<Integer, Double> seedInput = new HashMap<>();
        for (int idx : seed) {
            seedInput.put(idx, 1.5); // 种子信号强度
        }

        System.out.println(">>> 注入种子信号: " + seed);

        // 第一步使用种子
        system.tick(seedInput);
        imitationOutput.add(getExecutiveOutput());

        // 2. 后续步骤让系统自由运行
        for (int i = 1; i < steps; i++) {
            // 空输入，让网络自由"回荡"
            system.tick(new HashMap<>());

            // 记录执行区输出
            Set<Integer> output = getExecutiveOutput();
            imitationOutput.add(output);

            if (!output.isEmpty()) {
                System.out.printf("  Step %d: 执行区输出 %s%n", i, output);
            }
        }

        // 3. 退出模仿模式
        currentMode = Mode.IDLE;

        return imitationOutput;
    }

    /**
     * 获取执行区当前输出（已放电的神经元）
     */
    private Set<Integer> getExecutiveOutput() {
        Set<Integer> output = new HashSet<>();
        BrainRegion executive = system.getExecutiveRegion();

        for (int i = 0; i < executive.getNeuronCount(); i++) {
            if (executive.getNeuron(i).isFired()) {
                output.add(i);
            }
        }

        return output;
    }

    /**
     * 评估模仿准确度并给予奖惩
     * 
     * @return 准确度分数 (0.0 ~ 1.0)
     */
    public double evaluateAndReward() {
        if (imitationOutput.isEmpty()) {
            System.out.println("警告：没有模仿输出可评估");
            return 0.0;
        }

        // 计算匹配度
        double matchScore = memory.calculateMatchScore(imitationOutput);
        double rhythmScore = memory.calculateRhythmMatchScore(imitationOutput);

        // 综合分数（节奏更重要）
        double overallScore = matchScore * 0.3 + rhythmScore * 0.7;

        System.out.printf(">>> 模仿评估: 帧匹配=%.1f%%, 节奏匹配=%.1f%%, 综合=%.1f%%%n",
                matchScore * 100, rhythmScore * 100, overallScore * 100);

        // 根据分数给予奖惩
        // 50% 以上开始正奖励
        double reward = (overallScore - 0.5) * 20.0;
        if (reward > 0) {
            system.reward(reward);
            System.out.printf(">>> 模仿成功！奖励 %.1f%n", reward);
        } else {
            system.punish(Math.abs(reward));
            System.out.printf(">>> 模仿不准确，惩罚 %.1f%n", Math.abs(reward));
        }

        return overallScore;
    }

    /**
     * 完整的教学-模仿循环
     * 
     * @param teachingSequence 教学序列
     * @param imitationSteps   模仿步数
     * @return 模仿准确度
     */
    public double teachAndImitate(List<Map<Integer, Double>> teachingSequence, int imitationSteps) {
        // 1. 教学阶段
        System.out.println("\n=== 教学阶段 ===");
        enterObserveMode();

        for (Map<Integer, Double> input : teachingSequence) {
            observe(input);
        }

        exitObserveMode();

        // 2. 模仿阶段
        System.out.println("\n=== 模仿阶段 ===");
        // 使用教学序列的第一帧作为种子
        Set<Integer> seed = teachingSequence.isEmpty()
                ? new HashSet<>()
                : teachingSequence.get(0).keySet();

        imitate(seed, imitationSteps);

        // 3. 评估
        return evaluateAndReward();
    }

    // ============ 配置方法 ============

    public void setMirrorSyncStrength(double strength) {
        this.mirrorSyncStrength = strength;
    }

    public void setImprintingDopamine(double dopamine) {
        this.imprintingDopamine = dopamine;
    }

    // ============ Getters ============

    public Mode getCurrentMode() {
        return currentMode;
    }

    public SequenceMemory getMemory() {
        return memory;
    }

    public List<Set<Integer>> getLastImitationOutput() {
        return Collections.unmodifiableList(imitationOutput);
    }

    @Override
    public String toString() {
        return String.format("MirrorMechanism[mode=%s, memory=%s]",
                currentMode, memory);
    }
}
