package org.bedo.engine;

import org.bedo.core.BrainRegion;

import java.util.*;

/**
 * 好奇心模块 - 内在动机驱动的自主学习
 * 
 * 核心机制：
 * 1. 预测误差 → 好奇心激活 → 学习增强
 * 2. 新颖性检测 → 记忆优先
 * 3. 重复模式 → 习惯化 → 自动响应
 * 
 * 灵感来源：
 * - Intrinsic Curiosity Module (ICM)
 * - Novelty Detection
 * - Hebbian Learning
 */
public class CuriosityModule {

    // 预测模型
    private final PredictiveModel predictiveModel;

    // 新颖性检测
    private final Map<String, Integer> patternFrequency = new HashMap<>();
    private final int noveltyWindow = 100; // 最近 100 个模式

    // 好奇心状态
    private double curiosityLevel = 0.0;
    private double noveltyScore = 0.0;
    private double predictionError = 0.0;

    // 参数
    private double curiosityDecay = 0.95;
    private double noveltyThreshold = 0.3; // 新颖性阈值
    private double errorThreshold = 0.5; // 预测误差阈值

    // 历史记录
    private final Deque<Set<Integer>> recentPatterns = new ArrayDeque<>();

    // 待探索话题队列（按好奇心分数排序）
    private final Map<String, Double> explorationTopics = new LinkedHashMap<>();
    private final int maxExplorationQueue = 10;
    private String currentTopic = null; // 当前对话话题

    public CuriosityModule(BrainRegion associationRegion) {
        this.predictiveModel = new PredictiveModel(associationRegion);
    }

    /**
     * 处理新的神经激活模式，返回内在奖励
     * 
     * @param currentPattern 当前激活的神经元集合
     * @param context        上下文键（用于预测）
     * @return 内在奖励值（正=好奇，负=无聊）
     */
    public double processPattern(Set<Integer> currentPattern, String context) {
        if (currentPattern == null || currentPattern.isEmpty()) {
            return 0.0;
        }

        // 1. 计算预测误差
        Set<Integer> predicted = predictiveModel.predict(context);
        predictionError = computePredictionError(predicted, currentPattern);

        // 2. 检测新颖性
        noveltyScore = computeNovelty(currentPattern);

        // 调试日志
        System.out.printf(
                ">>> [DEBUG] Curiosity Calc | Pattern Size: %d | Predicted Size: %d | Error: %.2f | Novelty: %.2f%n",
                currentPattern.size(),
                predicted.size(),
                predictionError,
                noveltyScore);

        // 3. 更新预测模型
        predictiveModel.learn(context, currentPattern);

        // 4. 计算好奇心驱动的内在奖励
        double intrinsicReward = computeIntrinsicReward();

        // 5. 更新好奇心状态
        updateCuriosityState();

        // 6. 记录模式
        recordPattern(currentPattern);

        return intrinsicReward;
    }

    /**
     * 计算预测误差（IoU 的补数）
     */
    private double computePredictionError(Set<Integer> predicted, Set<Integer> actual) {
        if (predicted.isEmpty() && actual.isEmpty()) {
            return 0.0;
        }

        // 交集
        Set<Integer> intersection = new HashSet<>(predicted);
        intersection.retainAll(actual);

        // 并集
        Set<Integer> union = new HashSet<>(predicted);
        union.addAll(actual);

        // IoU (Intersection over Union)
        double iou = (double) intersection.size() / union.size();

        // 预测误差 = 1 - IoU
        return 1.0 - iou;
    }

    /**
     * 计算模式的新颖性
     */
    private double computeNovelty(Set<Integer> pattern) {
        String patternKey = patternToKey(pattern);
        int frequency = patternFrequency.getOrDefault(patternKey, 0);

        // 新颖性 = 1 / (1 + 频率)
        // 频率越高，新颖性越低
        return 1.0 / (1.0 + frequency);
    }

    /**
     * 计算内在奖励
     * 
     * 内在奖励 = 好奇心因子 * (预测误差 + 新颖性)
     */
    private double computeIntrinsicReward() {
        // 预测误差贡献（学习价值）
        double errorReward = 0.0;
        if (predictionError > errorThreshold) {
            // 高预测误差 = 高学习价值
            errorReward = predictionError * 2.0;
        }

        // 新颖性贡献（探索价值）
        double noveltyReward = 0.0;
        if (noveltyScore > noveltyThreshold) {
            // 高新颖性 = 高探索价值
            noveltyReward = noveltyScore * 1.5;
        }

        // 习惯化惩罚（重复模式）
        double habitPenalty = 0.0;
        if (noveltyScore < 0.1) {
            // 低新颖性 = 习惯化
            habitPenalty = -0.5;
        }

        return errorReward + noveltyReward + habitPenalty;
    }

    /**
     * 更新好奇心状态
     */
    private void updateCuriosityState() {
        // 1. 好奇心自然衰减 (基础代谢)
        curiosityLevel *= curiosityDecay;

        // 2. 瞬时好奇机制 (Instant Curiosity)
        // 如果遇到极高的新颖性或预测误差，好奇心应该立即飙升，而不是缓慢累积
        double maxStimulus = Math.max(noveltyScore, predictionError);

        if (maxStimulus > 0.7) {
            // 惊喜！好奇心直接拉满
            curiosityLevel = Math.max(curiosityLevel, 0.85);
            System.out.println(">>> [好奇心] ⚡️ 瞬时惊奇触发！(刺激度: " + String.format("%.2f", maxStimulus) + ")");
        } else if (maxStimulus > 0.4) {
            // 有点意思，显著增加
            curiosityLevel = Math.min(1.0, curiosityLevel + 0.4);
        } else if (maxStimulus > noveltyThreshold) {
            // 普通新奇，小幅增加
            curiosityLevel = Math.min(1.0, curiosityLevel + 0.2);
        }

        // 3. 限制范围
        curiosityLevel = Math.min(1.0, Math.max(0.0, curiosityLevel));
    }

    /**
     * 记录模式（用于频率统计）
     */
    private void recordPattern(Set<Integer> pattern) {
        String patternKey = patternToKey(pattern);

        // 更新频率
        patternFrequency.merge(patternKey, 1, Integer::sum);

        // 维护滑动窗口
        recentPatterns.addLast(pattern);
        if (recentPatterns.size() > noveltyWindow) {
            Set<Integer> oldPattern = recentPatterns.removeFirst();
            String oldKey = patternToKey(oldPattern);
            patternFrequency.computeIfPresent(oldKey, (k, v) -> v > 1 ? v - 1 : null);
        }
    }

    /**
     * 模式转换为字符串键
     */
    private String patternToKey(Set<Integer> pattern) {
        List<Integer> sorted = new ArrayList<>(pattern);
        Collections.sort(sorted);
        return sorted.toString();
    }

    // ============ 状态查询 ============

    public double getCuriosityLevel() {
        return curiosityLevel;
    }

    public double getNoveltyScore() {
        return noveltyScore;
    }

    public double getPredictionError() {
        return predictionError;
    }

    public boolean isHighCuriosity() {
        return curiosityLevel > 0.3; // 降低阈值以更容易触发
    }

    public boolean isNovel() {
        return noveltyScore > 0.2; // 降低新颖性阈值
    }

    public boolean isHabituated() {
        return noveltyScore < 0.1 && predictionError < 0.2;
    }

    /**
     * 获取状态摘要
     */
    public String getStatusSummary() {
        String state;
        if (isHighCuriosity()) {
            state = "🔍 好奇";
        } else if (isNovel()) {
            state = "✨ 新颖";
        } else if (isHabituated()) {
            state = "😴 习惯";
        } else {
            state = "😐 普通";
        }

        return String.format("%s (好奇: %.2f, 新颖: %.2f, 误差: %.2f)",
                state, curiosityLevel, noveltyScore, predictionError);
    }

    // ============ 配置 ============

    public void setCuriosityDecay(double decay) {
        this.curiosityDecay = decay;
    }

    public void setNoveltyThreshold(double threshold) {
        this.noveltyThreshold = threshold;
    }

    public void setErrorThreshold(double threshold) {
        this.errorThreshold = threshold;
    }

    // ============ 探索话题管理 ============

    /**
     * 记录当前话题（用于后续探索）
     */
    // 已探索话题历史 (防止重复探索)
    private final Set<String> exploredHistory = new HashSet<>();
    private final int maxHistorySize = 50;

    /**
     * 记录当前话题（用于后续探索）
     */
    public void setCurrentTopic(String topic) {
        this.currentTopic = topic;

        // 任何新话题都加入探索队列，分数由好奇心和新颖性决定
        // 调整权重：降低基础好奇心的影响，增加新颖性和预测误差的权重
        // 防止好奇心高涨时对所有事物都感兴趣
        double score = curiosityLevel * 0.5 + noveltyScore * 1.2 + predictionError * 0.8;

        // 只有分数足够高才值得探索
        if (score > 0.8) {
            System.out.println(">>> [好奇心] 话题: " + topic.substring(0, Math.min(20, topic.length())) +
                    "... 好奇心=" + String.format("%.2f", curiosityLevel) +
                    " 新颖性=" + String.format("%.2f", noveltyScore) +
                    " 预测误差=" + String.format("%.2f", predictionError) +
                    " -> 综合分: " + String.format("%.2f", score));
            addExplorationTopic(topic, score);
        }
    }

    /**
     * 添加待探索话题
     */
    public void addExplorationTopic(String topic, double curiosityScore) {
        if (topic == null || topic.isEmpty()) {
            return;
        }

        // 检查是否最近已探索过
        if (exploredHistory.contains(topic)) {
            return;
        }

        // 检查是否已经在队列中
        if (explorationTopics.containsKey(topic)) {
            // 如果新分数更高，则更新
            if (curiosityScore > explorationTopics.get(topic)) {
                explorationTopics.put(topic, curiosityScore);
                System.out.println(
                        ">>> [好奇心] 更新待探索话题: " + topic + " (分数 -> " + String.format("%.2f", curiosityScore) + ")");
            }
            return;
        }

        // 更新或添加话题
        explorationTopics.put(topic, curiosityScore);

        // 限制队列大小
        while (explorationTopics.size() > maxExplorationQueue) {
            // 移除好奇心最低的话题
            String lowestTopic = null;
            double lowestScore = Double.MAX_VALUE;
            for (Map.Entry<String, Double> entry : explorationTopics.entrySet()) {
                if (entry.getValue() < lowestScore) {
                    lowestScore = entry.getValue();
                    lowestTopic = entry.getKey();
                }
            }
            if (lowestTopic != null) {
                explorationTopics.remove(lowestTopic);
            }
        }

        System.out.println(">>> [好奇心] 新增待探索话题: " +
                topic.substring(0, Math.min(30, topic.length())) +
                " (分数: " + String.format("%.2f", curiosityScore) + ")");
    }

    /**
     * 标记话题为已探索
     */
    public void markAsExplored(String topic) {
        exploredHistory.add(topic);
        if (exploredHistory.size() > maxHistorySize) {
            // 简单的移除第一个 (Set 无序，这里简化处理，实际可以用 LinkedHashSet)
            Iterator<String> it = exploredHistory.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
    }

    /**
     * 获取好奇心最高的待探索话题
     */
    public String getTopExplorationTopic() {
        if (explorationTopics.isEmpty()) {
            return null;
        }

        String topTopic = null;
        double topScore = -1;
        for (Map.Entry<String, Double> entry : explorationTopics.entrySet()) {
            if (entry.getValue() > topScore) {
                topScore = entry.getValue();
                topTopic = entry.getKey();
            }
        }
        return topTopic;
    }

    /**
     * 移除已探索的话题
     */
    public void removeExplorationTopic(String topic) {
        explorationTopics.remove(topic);
    }

    /**
     * 获取所有待探索话题
     */
    public List<Map.Entry<String, Double>> getExplorationTopics() {
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(explorationTopics.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return sorted;
    }

    /**
     * 是否有待探索话题
     */
    public boolean hasExplorationTopics() {
        return !explorationTopics.isEmpty();
    }

    public String getCurrentTopic() {
        return currentTopic;
    }
}
