package org.bedo.gateway;

import org.bedo.core.Neuron;
import org.bedo.core.Synapse;
import org.bedo.core.BrainRegion;

import java.util.*;

/**
 * 通用感知网关 - 自动化数据到脉冲的转换
 * 
 * 实现"感受野自适应"机制：
 * - 自动解析输入数据的每个字段
 * - 动态创建对应的输入神经元通道
 * - 自适应阈值调整
 * - 自动特征归一化
 * 
 * 核心逻辑：
 * 全量映射 -> 自适应阈值 -> 普莱斯筛选
 * 系统会自动发现哪些字段对"生存"有价值
 */
public class UniversalSensoryGateway {

    // 通道映射：字段名 -> 神经元
    private final Map<String, InputChannel> channelMap = new HashMap<>();

    // 关联的感知脑区
    private BrainRegion sensoryRegion;

    // 自适应参数
    private final double defaultThreshold = 1.0;
    private final int historySize = 100; // 用于计算统计特性的历史窗口

    /**
     * 创建感知网关
     */
    public UniversalSensoryGateway() {
    }

    /**
     * 创建关联到脑区的感知网关
     */
    public UniversalSensoryGateway(BrainRegion sensoryRegion) {
        this.sensoryRegion = sensoryRegion;
    }

    /**
     * 自动摄入数据 - 将业务数据转化为神经脉冲
     * 
     * @param businessData 业务数据 (字段名 -> 值)
     * @param tick         当前时钟
     * @return 生成的电流映射 (神经元索引 -> 电流值)
     */
    public Map<Integer, Double> autoIngest(Map<String, Object> businessData, long tick) {
        Map<Integer, Double> spikeCurrents = new HashMap<>();

        if (businessData == null)
            return spikeCurrents;

        for (Map.Entry<String, Object> entry : businessData.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            // 1. 动态发现：如果出现新字段，自动创建感知通道
            InputChannel channel = channelMap.computeIfAbsent(key, k -> {
                int index = channelMap.size();
                return new InputChannel(k, index);
            });

            // 2. 编码：将值转化为电流
            double current = channel.encode(value);

            // 3. 只有超过阈值的变化才产生有效电流
            if (Math.abs(current) > 0.1) {
                spikeCurrents.put(channel.getNeuronIndex(), current);
            }
        }

        return spikeCurrents;
    }

    /**
     * 直接注入原始电流
     */
    public Map<Integer, Double> injectRaw(Map<String, Double> rawCurrents) {
        Map<Integer, Double> spikeCurrents = new HashMap<>();

        for (Map.Entry<String, Double> entry : rawCurrents.entrySet()) {
            String key = entry.getKey();
            double current = entry.getValue();

            InputChannel channel = channelMap.computeIfAbsent(key, k -> {
                int index = channelMap.size();
                return new InputChannel(k, index);
            });

            spikeCurrents.put(channel.getNeuronIndex(), current);
        }

        return spikeCurrents;
    }

    /**
     * 获取通道映射
     */
    public Map<String, InputChannel> getChannelMap() {
        return channelMap;
    }

    /**
     * 获取通道数量
     */
    public int getChannelCount() {
        return channelMap.size();
    }

    /**
     * 打印通道统计
     */
    public void printChannelStats() {
        System.out.println("\n=== 感知通道统计 ===");
        for (InputChannel channel : channelMap.values()) {
            System.out.printf("  %-20s: index=%d, mean=%.3f, std=%.3f%n",
                    channel.getName(), channel.getNeuronIndex(),
                    channel.getMean(), channel.getStd());
        }
    }

    /**
     * 输入通道 - 管理单个数据字段的感知
     */
    public static class InputChannel {
        private final String name;
        private final int neuronIndex;

        // 统计信息（用于自适应阈值）
        private final List<Double> history = new ArrayList<>();
        private double mean = 0;
        private double std = 1;
        private final int maxHistory = 100;

        public InputChannel(String name, int neuronIndex) {
            this.name = name;
            this.neuronIndex = neuronIndex;
        }

        /**
         * 编码值为电流
         */
        public double encode(Object value) {
            double numericValue = toNumeric(value);

            // 更新统计信息
            updateStats(numericValue);

            // 归一化：基于历史均值和标准差
            if (std > 0) {
                return (numericValue - mean) / std;
            }
            return numericValue;
        }

        /**
         * 将任意类型转为数值
         */
        private double toNumeric(Object value) {
            if (value == null)
                return 0.0;

            if (value instanceof Number) {
                return ((Number) value).doubleValue();
            } else if (value instanceof Boolean) {
                return (Boolean) value ? 2.0 : 0.0;
            } else if (value instanceof String) {
                String str = (String) value;
                // 简单的字符串编码：基于长度和特定关键词
                double base = str.length() * 0.1;

                // 检测负面关键词
                if (containsNegative(str)) {
                    base += 1.5;
                }
                return base;
            }
            return 0.0;
        }

        /**
         * 检测负面关键词
         */
        private boolean containsNegative(String str) {
            String lower = str.toLowerCase();
            String[] negatives = { "投诉", "差评", "退款", "骗", "延迟", "complaint", "refund", "bad", "slow" };
            for (String neg : negatives) {
                if (lower.contains(neg)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * 更新统计信息
         */
        private void updateStats(double value) {
            history.add(value);
            if (history.size() > maxHistory) {
                history.remove(0);
            }

            // 计算均值
            double sum = 0;
            for (double v : history) {
                sum += v;
            }
            mean = sum / history.size();

            // 计算标准差
            double sumSq = 0;
            for (double v : history) {
                sumSq += (v - mean) * (v - mean);
            }
            std = Math.sqrt(sumSq / history.size());
            if (std < 0.01)
                std = 1; // 避免除零
        }

        public String getName() {
            return name;
        }

        public int getNeuronIndex() {
            return neuronIndex;
        }

        public double getMean() {
            return mean;
        }

        public double getStd() {
            return std;
        }
    }
}
