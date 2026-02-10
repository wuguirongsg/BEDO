package org.bedo.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 脑区模型 - 神经元的功能集群
 * 
 * 模拟大脑皮层的功能分区特性：
 * - 区域内神经元集群管理
 * - 区域内循环连接（形成短期记忆回荡）
 * - 侧抑制机制（实现注意力聚焦）
 * - 区域间通信接口
 * 
 * 不同脑区可以有不同的参数特性：
 * - 感知区：leak 高（对变化敏感）
 * - 关联区：具有循环连接（信息回荡）
 * - 决策区：leak 低，阈值高（需要持续刺激才触发）
 */
public class BrainRegion {

    private final String name;
    private final List<Neuron> neurons;
    private final List<Synapse> internalSynapses; // 区域内突触
    private final Map<String, List<Synapse>> outgoingConnections; // 到其他区域的连接

    // 区域参数
    private final double defaultLeakRate;
    private final double defaultThreshold;
    private final boolean hasRecurrentConnections; // 是否具有自循环连接

    // 侧抑制参数
    private final double lateralInhibitionStrength;

    // 统计信息
    private int lastTickSpikeCount = 0;

    /**
     * 创建脑区
     * 
     * @param name         脑区名称
     * @param neuronCount  神经元数量
     * @param leakRate     默认泄漏率
     * @param threshold    默认阈值
     * @param hasRecurrent 是否具有循环连接
     */
    public BrainRegion(String name, int neuronCount, double leakRate, double threshold, boolean hasRecurrent) {
        this.name = name;
        this.neurons = new ArrayList<>();
        this.internalSynapses = new ArrayList<>();
        this.outgoingConnections = new HashMap<>();
        this.defaultLeakRate = leakRate;
        this.defaultThreshold = threshold;
        this.hasRecurrentConnections = hasRecurrent;
        this.lateralInhibitionStrength = 0.2;

        // 初始化神经元
        initializeNeurons(neuronCount);

        // 如果需要循环连接，建立内部连接
        if (hasRecurrent) {
            initializeRecurrentConnections();
        }
    }

    /**
     * 创建感知区（对变化敏感）
     */
    public static BrainRegion createSensoryRegion(String name, int neuronCount) {
        return new BrainRegion(name, neuronCount, 0.3, 1.0, false);
    }

    /**
     * 创建关联区（具有记忆回荡）
     */
    public static BrainRegion createAssociationRegion(String name, int neuronCount) {
        return new BrainRegion(name, neuronCount, 0.1, 1.0, true);
    }

    /**
     * 创建决策区（需要持续刺激）
     */
    public static BrainRegion createExecutiveRegion(String name, int neuronCount) {
        return new BrainRegion(name, neuronCount, 0.05, 1.0, false);
    }

    /**
     * 初始化神经元
     */
    private void initializeNeurons(int count) {
        for (int i = 0; i < count; i++) {
            String neuronId = name + "_N" + i;
            Neuron neuron = new Neuron(neuronId, 0.0, defaultThreshold, defaultLeakRate, 2);
            neurons.add(neuron);
        }
    }

    /**
     * 初始化循环连接（用于产生记忆回荡）
     */
    private void initializeRecurrentConnections() {
        // 建立自连接，形成循环回路
        for (int i = 0; i < neurons.size(); i++) {
            Neuron neuron = neurons.get(i);
            // 自连接
            Synapse selfSynapse = new Synapse(neuron, neuron, 0.4);
            internalSynapses.add(selfSynapse);

            // 与相邻神经元的连接（形成局部回路）
            if (i > 0) {
                Synapse lateralSynapse = new Synapse(neurons.get(i - 1), neuron, 0.2);
                internalSynapses.add(lateralSynapse);
            }
            if (i < neurons.size() - 1) {
                Synapse lateralSynapse = new Synapse(neuron, neurons.get(i + 1), 0.2);
                internalSynapses.add(lateralSynapse);
            }
        }
    }

    /**
     * 更新脑区内所有神经元状态
     * 
     * @param externalInputs 外部输入电流 (神经元索引 -> 电流值)
     * @param currentTick    当前时钟
     * @return 本次 tick 的脉冲发放次数
     */
    public int update(Map<Integer, Double> externalInputs, long currentTick) {
        int spikeCount = 0;
        List<Neuron> firedNeurons = new ArrayList<>();

        // 1. 更新每个神经元
        for (int i = 0; i < neurons.size(); i++) {
            Neuron neuron = neurons.get(i);
            double externalCurrent = externalInputs.getOrDefault(i, 0.0);

            boolean fired = neuron.processDynamics(externalCurrent, currentTick);

            if (fired) {
                spikeCount++;
                firedNeurons.add(neuron);
            }
        }

        // 2. 应用侧抑制（胜者为王机制）
        if (!firedNeurons.isEmpty()) {
            applyLateralInhibition(firedNeurons);
        }

        // 3. 更新内部突触的 STDP
        for (Synapse synapse : internalSynapses) {
            if (synapse.getTarget().isFired()) {
                synapse.onPostsynapticSpike(currentTick);
            }
            synapse.decayTrace();
        }

        this.lastTickSpikeCount = spikeCount;
        return spikeCount;
    }

    /**
     * 注入外部电流到指定神经元
     */
    public void injectCurrent(int neuronIndex, double current) {
        if (neuronIndex >= 0 && neuronIndex < neurons.size()) {
            neurons.get(neuronIndex).addInputCurrent(current);
        }
    }

    /**
     * 注入外部电流（批量）
     */
    public void injectCurrents(Map<Integer, Double> currents) {
        currents.forEach(this::injectCurrent);
    }

    /**
     * 应用侧抑制：当某个神经元放电时，抑制同区域其他神经元
     */
    private void applyLateralInhibition(List<Neuron> winners) {
        for (Neuron neuron : neurons) {
            if (!winners.contains(neuron)) {
                neuron.subtractVoltage(lateralInhibitionStrength);
            }
        }
    }

    /**
     * 建立到另一个脑区的连接
     * 
     * @param targetRegion      目标脑区
     * @param connectionPattern 连接模式: "full" (全连接), "one-to-one" (一对一)
     * @param initialWeight     初始权重
     * @return 创建的突触列表
     */
    public List<Synapse> connectTo(BrainRegion targetRegion, String connectionPattern, double initialWeight) {
        List<Synapse> newSynapses = new ArrayList<>();

        if ("full".equals(connectionPattern)) {
            // 全连接
            for (Neuron source : this.neurons) {
                for (Neuron target : targetRegion.neurons) {
                    Synapse synapse = new Synapse(source, target, initialWeight);
                    newSynapses.add(synapse);
                }
            }
        } else if ("one-to-one".equals(connectionPattern)) {
            // 一对一连接
            int minSize = Math.min(this.neurons.size(), targetRegion.neurons.size());
            for (int i = 0; i < minSize; i++) {
                Synapse synapse = new Synapse(this.neurons.get(i), targetRegion.neurons.get(i), initialWeight);
                newSynapses.add(synapse);
            }
        }

        outgoingConnections.put(targetRegion.getName(), newSynapses);
        return newSynapses;
    }

    /**
     * 获取到指定脑区的突触列表
     */
    public List<Synapse> getConnectionsTo(String regionName) {
        return outgoingConnections.getOrDefault(regionName, new ArrayList<>());
    }

    /**
     * 获取所有突触（内部 + 外部）
     */
    public List<Synapse> getAllSynapses() {
        List<Synapse> allSynapses = new ArrayList<>(internalSynapses);
        outgoingConnections.values().forEach(allSynapses::addAll);
        return allSynapses;
    }

    /**
     * 检查是否有任何神经元处于活跃状态（电位超过阈值一定比例）
     */
    public boolean isActive(double thresholdRatio) {
        for (Neuron neuron : neurons) {
            if (neuron.getVoltage() >= neuron.getThreshold() * thresholdRatio) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取脑区的平均活跃度
     */
    public double getAverageActivity() {
        if (neurons.isEmpty())
            return 0.0;
        double sum = 0;
        for (Neuron neuron : neurons) {
            sum += neuron.getVoltage();
        }
        return sum / neurons.size();
    }

    /**
     * 重置脑区状态
     */
    public void reset() {
        for (Neuron neuron : neurons) {
            neuron.reset();
        }
        for (Synapse synapse : internalSynapses) {
            synapse.clearTrace();
        }
    }

    // ============ Getters ============

    public String getName() {
        return name;
    }

    public List<Neuron> getNeurons() {
        return neurons;
    }

    public Neuron getNeuron(int index) {
        if (index >= 0 && index < neurons.size()) {
            return neurons.get(index);
        }
        return null;
    }

    public int getNeuronCount() {
        return neurons.size();
    }

    public int getLastTickSpikeCount() {
        return lastTickSpikeCount;
    }

    public List<Synapse> getInternalSynapses() {
        return internalSynapses;
    }

    public boolean hasRecurrentConnections() {
        return hasRecurrentConnections;
    }

    @Override
    public String toString() {
        return String.format("BrainRegion[%s: neurons=%d, synapses=%d, lastSpikes=%d]",
                name, neurons.size(), getAllSynapses().size(), lastTickSpikeCount);
    }
}
