package org.bedo.core;

import java.util.*;

/**
 * 原始感知编码器 - 不预设任何语义知识
 * 
 * 像婴儿/小动物一样从最基础的感知开始：
 * - 将输入转化为"原子级"信号
 * - 每个字符/符号激活对应的神经元
 * - 让神经网络自己发现模式
 * 
 * 设计原则：
 * 1. 不做任何语义判断（没有"投诉=危险"这样的预设）
 * 2. 只是"看到什么激活什么"
 * 3. 保留时间信息（字符出现的顺序）
 */
public class RawSensoryEncoder {

    // 字符到神经元的映射
    private final Map<Character, Integer> charToNeuronMap = new HashMap<>();

    // 动态分配的神经元计数
    private int nextNeuronIndex = 0;

    // 最大神经元数量限制
    private final int maxNeurons;

    // 未知字符的默认神经元
    private int unknownCharNeuron = -1;

    /**
     * 创建原始感知编码器
     * 
     * @param maxNeurons 最大感知神经元数量
     */
    public RawSensoryEncoder(int maxNeurons) {
        this.maxNeurons = maxNeurons;
        // 预留一个神经元给未知字符
        this.unknownCharNeuron = maxNeurons - 1;
    }

    /**
     * 使用默认配置创建编码器（256个神经元，覆盖常用字符）
     */
    public RawSensoryEncoder() {
        this(256);
    }

    /**
     * 将字符串编码为脉冲模式
     * 
     * @param input 输入字符串
     * @return 脉冲模式（包含时间信息）
     */
    public SpikePattern encode(String input) {
        if (input == null || input.isEmpty()) {
            return new SpikePattern();
        }

        SpikePattern pattern = new SpikePattern();

        for (int timeStep = 0; timeStep < input.length(); timeStep++) {
            char c = input.charAt(timeStep);
            int neuronId = getOrCreateNeuron(c);

            // 时间编码：字符在字符串中的位置 = 脉冲发放的时间步
            pattern.addSpike(neuronId, timeStep);
        }

        return pattern;
    }

    /**
     * 将脉冲模式转换为即时电流映射（用于单tick输入）
     * 
     * @param input 输入字符串
     * @return 神经元索引 -> 电流值
     */
    public Map<Integer, Double> encodeAsCurrents(String input) {
        Map<Integer, Double> currents = new HashMap<>();

        if (input == null || input.isEmpty()) {
            return currents;
        }

        // 统计每个字符出现的频率
        Map<Integer, Integer> neuronCounts = new HashMap<>();

        for (char c : input.toCharArray()) {
            int neuronId = getOrCreateNeuron(c);
            neuronCounts.merge(neuronId, 1, Integer::sum);
        }

        // 将频率转换为电流强度
        for (Map.Entry<Integer, Integer> entry : neuronCounts.entrySet()) {
            // 出现次数越多，电流越强
            // 提高基础电流系数到 1.2，确保即使单次出现也能触发输入神经元放电
            double current = Math.min(3.0, entry.getValue() * 1.2);
            currents.put(entry.getKey(), current);
        }

        return currents;
    }

    /**
     * 将字符串编码为电流映射，并限制在指定的神经元范围内
     * 
     * @param input             输入字符串
     * @param targetNeuronCount 目标神经元数量（感知区大小）
     * @return 神经元索引 -> 电流值（索引在 0 到 targetNeuronCount-1 之间）
     */
    public Map<Integer, Double> encodeToRange(String input, int targetNeuronCount) {
        Map<Integer, Double> currents = new HashMap<>();

        if (input == null || input.isEmpty() || targetNeuronCount <= 0) {
            return currents;
        }

        // 统计每个字符出现的频率，并映射到目标范围
        Map<Integer, Integer> neuronCounts = new HashMap<>();

        for (char c : input.toCharArray()) {
            // 使用字符的 hashCode 将其映射到目标范围
            int rawIndex = getOrCreateNeuron(c);
            int mappedIndex = rawIndex % targetNeuronCount;
            neuronCounts.merge(mappedIndex, 1, Integer::sum);
        }

        // 将频率转换为电流强度
        for (Map.Entry<Integer, Integer> entry : neuronCounts.entrySet()) {
            // 出现次数越多，电流越强
            // 提高基础电流系数到 1.2，确保即使单次出现也能触发输入神经元放电
            double current = Math.min(3.0, entry.getValue() * 1.2);
            currents.put(entry.getKey(), current);
        }

        return currents;
    }

    /**
     * 获取或创建字符对应的神经元
     */
    private int getOrCreateNeuron(char c) {
        // 如果已经有映射，直接返回
        if (charToNeuronMap.containsKey(c)) {
            return charToNeuronMap.get(c);
        }

        // 如果还有空间，创建新映射
        if (nextNeuronIndex < maxNeurons - 1) {
            charToNeuronMap.put(c, nextNeuronIndex);
            return nextNeuronIndex++;
        }

        // 否则返回未知字符神经元
        return unknownCharNeuron;
    }

    /**
     * 预注册常用字符（可选，用于固定神经元分配）
     */
    public void preregisterCharacters(String characters) {
        for (char c : characters.toCharArray()) {
            getOrCreateNeuron(c);
        }
    }

    /**
     * 预注册常用汉字（可选）
     */
    public void preregisterCommonChinese() {
        // 常用汉字
        String common = "的一是了我不人在他有这个上们来到时大地为子中你说生国年着就那和要她出也得里后自以会家可下而过天去能对小多然于心学么之都好看起发当没成只如事把还用第样道想作种开美总从无情己面最女但现前些所同日手又行意动方期它头经长儿回位分爱老因很给名法间斯知世什两次使身者被高已亲其进此话常与活正感见明问力理尔点文几定本公特做外孩相西果走将月十实向声车全信重三机工物气每并别真打太新比才便夫再书部水像眼少家经";
        preregisterCharacters(common);
    }

    /**
     * 获取已注册的神经元数量
     */
    public int getRegisteredNeuronCount() {
        return nextNeuronIndex;
    }

    /**
     * 获取字符到神经元的映射（只读）
     */
    public Map<Character, Integer> getCharMapping() {
        return Collections.unmodifiableMap(charToNeuronMap);
    }

    /**
     * 脉冲模式 - 包含时间信息的脉冲序列
     */
    public static class SpikePattern {
        // 神经元ID -> 脉冲发放时间列表
        private final Map<Integer, List<Integer>> spikes = new HashMap<>();

        // 总时间步数
        private int totalTimeSteps = 0;

        public void addSpike(int neuronId, int timeStep) {
            spikes.computeIfAbsent(neuronId, k -> new ArrayList<>()).add(timeStep);
            totalTimeSteps = Math.max(totalTimeSteps, timeStep + 1);
        }

        /**
         * 获取指定时间步的活跃神经元
         */
        public Set<Integer> getActiveNeuronsAt(int timeStep) {
            Set<Integer> active = new HashSet<>();
            for (Map.Entry<Integer, List<Integer>> entry : spikes.entrySet()) {
                if (entry.getValue().contains(timeStep)) {
                    active.add(entry.getKey());
                }
            }
            return active;
        }

        /**
         * 获取指定时间步的电流映射
         */
        public Map<Integer, Double> getCurrentsAt(int timeStep) {
            Map<Integer, Double> currents = new HashMap<>();
            for (int neuronId : getActiveNeuronsAt(timeStep)) {
                currents.put(neuronId, 1.5); // 标准脉冲电流
            }
            return currents;
        }

        /**
         * 获取所有活跃的神经元
         */
        public Set<Integer> getAllActiveNeurons() {
            return spikes.keySet();
        }

        public int getTotalTimeSteps() {
            return totalTimeSteps;
        }

        public Map<Integer, List<Integer>> getAllSpikes() {
            return spikes;
        }

        @Override
        public String toString() {
            return String.format("SpikePattern[neurons=%d, timeSteps=%d]",
                    spikes.size(), totalTimeSteps);
        }
    }
}
