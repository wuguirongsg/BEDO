package org.bedo.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 神经元模型 - Leaky Integrate-and-Fire (LIF)
 * 
 * 模拟生物神经元的电生理特性：
 * - 膜电位积聚 (Integrate)
 * - 电荷泄漏 (Leaky)
 * - 脉冲发放 (Fire)
 * - 不应期 (Refractory Period)
 * 
 * 膜电位动力学方程:
 * dV/dt = -(V - V_rest) / τ + I_input
 */
public class Neuron {
    
    private final String id;
    
    // 膜电位相关参数
    private double voltage = 0.0;           // 当前膜电位 V
    private final double restVoltage;       // 静息电位 V_rest
    private final double threshold;         // 发放阈值
    private final double leakRate;          // 泄漏率 (1/τ)
    
    // 时间相关参数
    private final int refractoryTicks;      // 不应期时长(tick数)
    private long lastSpikeTime = -1000;     // 上次脉冲发放时间
    
    // 输入累积
    private double inputBuffer = 0.0;       // 输入电流缓冲
    
    // 连接关系
    private final List<Synapse> outgoingSynapses = new ArrayList<>();
    
    // 状态标记
    private boolean fired = false;          // 当前tick是否发放了脉冲
    
    /**
     * 创建一个具有默认参数的神经元
     */
    public Neuron(String id) {
        this(id, 0.0, 1.0, 0.15, 2);
    }
    
    /**
     * 创建一个具有自定义参数的神经元
     * 
     * @param id 神经元标识符
     * @param restVoltage 静息电位
     * @param threshold 发放阈值
     * @param leakRate 泄漏率 (0-1之间)
     * @param refractoryTicks 不应期tick数
     */
    public Neuron(String id, double restVoltage, double threshold, double leakRate, int refractoryTicks) {
        this.id = id;
        this.restVoltage = restVoltage;
        this.threshold = threshold;
        this.leakRate = leakRate;
        this.refractoryTicks = refractoryTicks;
        this.voltage = restVoltage;
    }
    
    /**
     * 处理神经元动力学 - LIF 模型核心
     * 
     * @param inputCurrent 当前时刻的输入电流
     * @param currentTick 当前系统时钟
     * @return 是否产生了脉冲 (Spike)
     */
    public boolean processDynamics(double inputCurrent, long currentTick) {
        this.fired = false;
        
        // 1. 检查是否在不应期（刚放完电，神经元需要"休息"）
        if (currentTick - lastSpikeTime < refractoryTicks) {
            voltage = restVoltage;
            return false;
        }
        
        // 2. 泄漏过程 (Leaky)：电位随时间向静息电位回归
        // V = V + (V_rest - V) * leak_rate
        voltage = voltage + (restVoltage - voltage) * leakRate;
        
        // 3. 积分过程 (Integrate)：累加外界输入电流
        voltage += inputCurrent + inputBuffer;
        inputBuffer = 0.0; // 清空输入缓冲
        
        // 4. 发放判定 (Fire)：检查是否超过阈值
        if (voltage >= threshold) {
            voltage = restVoltage;  // 放电后重置电位
            lastSpikeTime = currentTick;
            this.fired = true;
            
            // 触发所有输出突触传递信号
            for (Synapse synapse : outgoingSynapses) {
                synapse.onPresynapticSpike(currentTick);
            }
            
            return true;
        }
        
        return false;
    }
    
    /**
     * 添加输入电流到缓冲区（由突触调用）
     */
    public void addInputCurrent(double current) {
        this.inputBuffer += current;
    }
    
    /**
     * 减少膜电位（用于侧抑制机制）
     */
    public void subtractVoltage(double amount) {
        this.voltage = Math.max(restVoltage, this.voltage - amount);
    }
    
    /**
     * 添加输出突触
     */
    public void addOutgoingSynapse(Synapse synapse) {
        this.outgoingSynapses.add(synapse);
    }
    
    /**
     * 移除输出突触
     */
    public void removeOutgoingSynapse(Synapse synapse) {
        this.outgoingSynapses.remove(synapse);
    }
    
    // ============ Getters ============
    
    public String getId() {
        return id;
    }
    
    public double getVoltage() {
        return voltage;
    }
    
    public boolean isFired() {
        return fired;
    }
    
    public long getLastSpikeTime() {
        return lastSpikeTime;
    }
    
    public double getThreshold() {
        return threshold;
    }
    
    public List<Synapse> getOutgoingSynapses() {
        return outgoingSynapses;
    }
    
    /**
     * 重置神经元状态
     */
    public void reset() {
        this.voltage = restVoltage;
        this.inputBuffer = 0.0;
        this.lastSpikeTime = -1000;
        this.fired = false;
    }
    
    @Override
    public String toString() {
        return String.format("Neuron[%s: V=%.3f, fired=%b]", id, voltage, fired);
    }
}
