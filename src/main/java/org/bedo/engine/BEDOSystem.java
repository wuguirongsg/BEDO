package org.bedo.engine;

import org.bedo.config.BEDOConfig;
import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.core.Synapse;

import java.util.*;

/**
 * BEDO 系统驱动器 - 数字生物的"心跳"
 * 
 * 负责协调所有生物模块的运行：
 * - 多脑区调度与信号传递
 * - 时钟周期管理
 * - 进化周期触发
 * - 全局状态维护
 * 
 * 系统生命周期：
 * 1. 感知态 (Perception): 接收外部信号
 * 2. 联想态 (Association): 信号在循环层回荡
 * 3. 生存态 (Survival): 消耗能量进行决策
 * 4. 演进态 (Evolution): 普莱斯方程重构突触
 */
public class BEDOSystem {

    // 脑区
    private BrainRegion sensoryRegion; // 感知区
    private BrainRegion associationRegion; // 关联区
    private BrainRegion executiveRegion; // 决策区

    // 跨区突触
    private List<Synapse> sensoryToAssociation;
    private List<Synapse> associationToExecutive;

    // 引擎模块
    private final MetabolismManager metabolism;
    private final PriceEvolutionEngine evolutionEngine;
    private final DopamineModulator dopamineModulator;

    // 时钟与周期
    private long currentTick = 0;
    private final int epochSize; // 进化周期大小（多少tick进行一次进化）

    // 状态追踪
    private int totalSpikes = 0;
    private boolean executiveTriggered = false;

    /**
     * 创建 BEDO 系统（从配置读取神经元规模）
     */
    public BEDOSystem() {
        this(BEDOConfig.getInstance().getSensoryNeuronCount(),
                BEDOConfig.getInstance().getAssociationNeuronCount(),
                BEDOConfig.getInstance().getExecutiveNeuronCount(),
                1000);
    }

    /**
     * 创建 BEDO 系统
     * 
     * @param sensoryNeurons     感知区神经元数量
     * @param associationNeurons 关联区神经元数量
     * @param executiveNeurons   决策区神经元数量
     * @param epochSize          进化周期大小
     */
    public BEDOSystem(int sensoryNeurons, int associationNeurons, int executiveNeurons, int epochSize) {
        // 初始化引擎模块
        this.metabolism = new MetabolismManager();
        this.evolutionEngine = new PriceEvolutionEngine();
        this.dopamineModulator = new DopamineModulator(metabolism);
        this.epochSize = epochSize;

        // 初始化脑区
        initializeBrain(sensoryNeurons, associationNeurons, executiveNeurons);
    }

    /**
     * 初始化大脑结构
     */
    private void initializeBrain(int sensoryCount, int associationCount, int executiveCount) {
        // 创建三个功能分区
        sensoryRegion = BrainRegion.createSensoryRegion("Sensory", sensoryCount);
        associationRegion = BrainRegion.createAssociationRegion("Association", associationCount);
        executiveRegion = BrainRegion.createExecutiveRegion("Executive", executiveCount);

        // 建立跨区连接 (提高权重以确保信号能传导到决策区)
        sensoryToAssociation = sensoryRegion.connectTo(associationRegion, "full", 0.5);
        associationToExecutive = associationRegion.connectTo(executiveRegion, "full", 0.5);

        System.out.println(">>> BEDO 大脑初始化完成");
        System.out.println("    感知区: " + sensoryCount + " 神经元");
        System.out.println("    关联区: " + associationCount + " 神经元 (循环连接)");
        System.out.println("    决策区: " + executiveCount + " 神经元");
        System.out.println("    跨区突触: " + (sensoryToAssociation.size() + associationToExecutive.size()));
    }

    /**
     * 执行一个时钟周期 (tick)
     * 
     * @param externalInputs 外部输入 (感知神经元索引 -> 电流值)
     * @return 决策区是否被触发
     */
    public boolean tick(Map<Integer, Double> externalInputs) {
        currentTick++;
        int tickSpikes = 0;

        // 1. 感知层：接收外部信号
        int sensorySpikes = sensoryRegion.update(
                externalInputs != null ? externalInputs : new HashMap<>(),
                currentTick);
        tickSpikes += sensorySpikes;

        // 2. 跨区传导：感知 -> 关联
        propagateSynapses(sensoryToAssociation, currentTick);

        // 3. 关联层：信号回荡
        int associationSpikes = associationRegion.update(new HashMap<>(), currentTick);
        tickSpikes += associationSpikes;

        // 4. 跨区传导：关联 -> 决策
        propagateSynapses(associationToExecutive, currentTick);

        // 5. 决策层：输出判断
        int executiveSpikes = executiveRegion.update(new HashMap<>(), currentTick);
        tickSpikes += executiveSpikes;

        // 6. 更新 STDP 和资格迹
        updateSTDP(currentTick);
        dopamineModulator.decayAllTraces(getAllSynapses());

        // 7. 代谢消耗
        metabolism.consume(tickSpikes);

        // 8. 检查进化周期
        if (currentTick % epochSize == 0) {
            triggerEvolution();
        }

        // 9. 更新状态
        totalSpikes += tickSpikes;
        executiveTriggered = executiveSpikes > 0;

        return executiveTriggered;
    }

    /**
     * 传递突触信号
     */
    private void propagateSynapses(List<Synapse> synapses, long tick) {
        for (Synapse s : synapses) {
            if (!s.isDead() && s.getSource().isFired()) {
                s.onPresynapticSpike(tick);
            }
        }
    }

    /**
     * 更新 STDP
     */
    private void updateSTDP(long tick) {
        // 更新跨区突触的 STDP
        for (Synapse s : sensoryToAssociation) {
            if (s.getTarget().isFired()) {
                s.onPostsynapticSpike(tick);
            }
        }
        for (Synapse s : associationToExecutive) {
            if (s.getTarget().isFired()) {
                s.onPostsynapticSpike(tick);
            }
        }
    }

    /**
     * 触发进化周期
     */
    private void triggerEvolution() {
        double survivalPressure = metabolism.getSurvivalPressure();

        System.out.println("\n--- 进化周期 " + (currentTick / epochSize) + " ---");
        System.out.println("    " + metabolism);

        List<Synapse> allSynapses = getAllSynapses();
        PriceEvolutionEngine.EvolutionResult result = evolutionEngine.evolve(allSynapses, survivalPressure);

        System.out.println("    进化结果: " + result);
    }

    /**
     * 给予奖励（正确预测/行为后调用）
     */
    public void reward(double amount) {
        dopamineModulator.giveReward(getAllSynapses(), amount);
    }

    /**
     * 给予惩罚（错误预测/行为后调用）
     */
    public void punish(double amount) {
        dopamineModulator.givePunishment(getAllSynapses(), amount);
    }

    /**
     * 注入外部信号到感知层
     */
    public void injectSensoryInput(int neuronIndex, double current) {
        sensoryRegion.injectCurrent(neuronIndex, current);
    }

    /**
     * 获取所有突触
     */
    public List<Synapse> getAllSynapses() {
        List<Synapse> all = new ArrayList<>();
        all.addAll(sensoryRegion.getAllSynapses());
        all.addAll(associationRegion.getAllSynapses());
        all.addAll(executiveRegion.getAllSynapses());
        all.addAll(sensoryToAssociation);
        all.addAll(associationToExecutive);
        return all;
    }

    /**
     * 检查决策区是否刚被触发
     */
    public boolean isExecutiveTriggered() {
        return executiveTriggered;
    }

    /**
     * 获取决策区的活跃度
     */
    public double getExecutiveActivity() {
        return executiveRegion.getAverageActivity();
    }

    /**
     * 检查系统是否存活
     */
    public boolean isAlive() {
        return !metabolism.isDead();
    }

    /**
     * 重置系统状态
     */
    public void reset() {
        currentTick = 0;
        totalSpikes = 0;
        executiveTriggered = false;

        sensoryRegion.reset();
        associationRegion.reset();
        executiveRegion.reset();

        metabolism.reset();
        dopamineModulator.resetStats();
    }

    /**
     * 打印系统状态摘要
     */
    public void printStatus() {
        System.out.println("\n=== BEDO 系统状态 ===");
        System.out.println("Tick: " + currentTick);
        System.out.println("总脉冲: " + totalSpikes);
        System.out.println(metabolism);
        System.out.println(evolutionEngine);
        System.out.println(dopamineModulator);
        System.out.println("感知区: " + sensoryRegion);
        System.out.println("关联区: " + associationRegion);
        System.out.println("决策区: " + executiveRegion);

        // 打印关键突触权重
        System.out.println("\n关键突触权重:");
        for (int i = 0; i < Math.min(5, sensoryToAssociation.size()); i++) {
            Synapse s = sensoryToAssociation.get(i);
            System.out.printf("  %s: %.3f%n", s.getId(), s.getWeight());
        }
    }

    // ============ Getters ============

    public long getCurrentTick() {
        return currentTick;
    }

    public int getTotalSpikes() {
        return totalSpikes;
    }

    public MetabolismManager getMetabolism() {
        return metabolism;
    }

    public PriceEvolutionEngine getEvolutionEngine() {
        return evolutionEngine;
    }

    public DopamineModulator getDopamineModulator() {
        return dopamineModulator;
    }

    public BrainRegion getSensoryRegion() {
        return sensoryRegion;
    }

    public BrainRegion getAssociationRegion() {
        return associationRegion;
    }

    public BrainRegion getExecutiveRegion() {
        return executiveRegion;
    }

    @Override
    public String toString() {
        return String.format("BEDOSystem[tick=%d, spikes=%d, alive=%b]",
                currentTick, totalSpikes, isAlive());
    }
}
