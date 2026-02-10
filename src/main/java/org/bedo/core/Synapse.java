package org.bedo.core;

/**
 * 突触模型 - 神经元之间的连接
 * 
 * 突触是存储"知识"和"适应度"的载体，实现了：
 * - 权重管理：连接强度
 * - 资格迹 (Eligibility Trace)：临时记忆，等待多巴胺确认
 * - STDP (Spike-Timing Dependent Plasticity)：基于脉冲时间的可塑性
 * - 适应度记录：用于普莱斯方程进化
 * 
 * STDP 规则:
 * - 若 pre 在 post 之前放电 (Δt > 0): 增强连接 (LTP)
 * - 若 pre 在 post 之后放电 (Δt < 0): 削弱连接 (LTD)
 */
public class Synapse {

    private final String id;
    private final Neuron source; // 突触前神经元
    private final Neuron target; // 突触后神经元

    // 权重与可塑性参数
    private double weight; // 突触权重 (性状 z)
    private double eligibilityTrace; // 资格迹 (临时记忆)
    private double accumulatedFitness; // 累积适应度 (用于普莱斯方程)

    // STDP 参数
    private static final double A_PLUS = 0.1; // LTP 增强幅度
    private static final double A_MINUS = 0.05; // LTD 削弱幅度
    private static final double TAU_PLUS = 20.0; // LTP 时间常数
    private static final double TAU_MINUS = 20.0; // LTD 时间常数

    // 资格迹衰减参数 (0.95使资格迹保持更久，支持延迟奖励学习)
    private static final double TRACE_DECAY = 0.95; // 资格迹衰减率

    // 权重约束
    private static final double MIN_WEIGHT = 0.0;
    private static final double MAX_WEIGHT = 2.0;

    // 状态标记
    private boolean dead = false; // 突触是否已被修剪

    /**
     * 创建突触连接
     * 
     * @param source        突触前神经元
     * @param target        突触后神经元
     * @param initialWeight 初始权重
     */
    public Synapse(Neuron source, Neuron target, double initialWeight) {
        this.id = source.getId() + "->" + target.getId();
        this.source = source;
        this.target = target;
        this.weight = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, initialWeight));
        this.eligibilityTrace = 0.0;
        this.accumulatedFitness = 0.0;

        // 注册到源神经元
        source.addOutgoingSynapse(this);
    }

    /**
     * 当突触前神经元发放脉冲时调用
     * 将信号传递给目标神经元，并更新资格迹
     */
    public void onPresynapticSpike(long currentTick) {
        if (dead)
            return;

        // 将加权信号传递给目标神经元
        target.addInputCurrent(weight);

        // 更新资格迹：标记这次因果关系可能对生存有意义
        eligibilityTrace += 1.0;
    }

    /**
     * 当突触后神经元发放脉冲时调用 (用于 STDP)
     */
    public void onPostsynapticSpike(long currentTick) {
        if (dead)
            return;

        // 计算时间差 Δt = t_post - t_pre
        long deltaT = currentTick - source.getLastSpikeTime();

        // 应用 STDP 规则
        if (deltaT > 0 && deltaT <= TAU_PLUS * 3) {
            // 前神经元先于后神经元放电：增强连接 (LTP)
            double delta = A_PLUS * Math.exp(-deltaT / TAU_PLUS);
            eligibilityTrace += delta;
        } else if (deltaT < 0 && Math.abs(deltaT) <= TAU_MINUS * 3) {
            // 后神经元先于前神经元放电：削弱连接 (LTD)
            double delta = A_MINUS * Math.exp(deltaT / TAU_MINUS);
            eligibilityTrace -= delta;
        }
    }

    /**
     * 衰减资格迹 (每个 tick 调用)
     */
    public void decayTrace() {
        eligibilityTrace *= TRACE_DECAY;
    }

    /**
     * 直接增加资格迹（用于条件反射学习）
     * 
     * @param amount 增加量
     */
    public void boostTrace(double amount) {
        eligibilityTrace += amount;
    }

    /**
     * 应用多巴胺调节：将资格迹转化为权重变化
     * 
     * @param dopamineLevel 多巴胺水平 (正值=奖励，负值=惩罚)
     */
    public void applyDopamineModulation(double dopamineLevel) {
        if (dead)
            return;

        // 将资格迹转化为权重变化
        double deltaWeight = eligibilityTrace * dopamineLevel * 0.1;
        weight = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight + deltaWeight));

        // 记录适应度（用于普莱斯方程）
        if (dopamineLevel > 0) {
            accumulatedFitness += eligibilityTrace * dopamineLevel;
        }
    }

    /**
     * 添加适应度记录
     */
    public void addFitness(double fitness) {
        this.accumulatedFitness += fitness;
    }

    /**
     * 清除资格迹（在奖励发放后调用）
     */
    public void clearTrace() {
        this.eligibilityTrace = 0.0;
    }

    /**
     * 重置一个进化世代的数据
     */
    public void resetGenerationData() {
        this.accumulatedFitness = 0.0;
    }

    /**
     * 检查并执行突触修剪
     * 当权重过低时，标记突触为死亡状态
     */
    public void checkPruning(double threshold) {
        if (weight < threshold) {
            dead = true;
            source.removeOutgoingSynapse(this);
        }
    }

    // ============ Getters & Setters ============

    public String getId() {
        return id;
    }

    public Neuron getSource() {
        return source;
    }

    public Neuron getTarget() {
        return target;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight));
    }

    public double getEligibilityTrace() {
        return eligibilityTrace;
    }

    public double getAccumulatedFitness() {
        return accumulatedFitness;
    }

    public boolean isDead() {
        return dead;
    }

    public void setDead(boolean dead) {
        this.dead = dead;
        if (dead) {
            source.removeOutgoingSynapse(this);
        }
    }

    @Override
    public String toString() {
        return String.format("Synapse[%s: w=%.3f, trace=%.3f, fitness=%.3f, dead=%b]",
                id, weight, eligibilityTrace, accumulatedFitness, dead);
    }
}
