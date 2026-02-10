package org.bedo.engine;

import org.bedo.core.BrainRegion;
import org.bedo.core.Synapse;

import java.util.*;

/**
 * 预测模型 - 基于 Hebbian 学习的下一状态预测
 * 
 * 核心思想：
 * - 相邻时刻共同激活的神经元形成预测关联
 * - 给定上下文，预测可能激活的神经元
 * 
 * 预测规则：
 * context → pattern1 (频率高) → 预测 pattern1
 * context → pattern2 (频率低) → 不预测 pattern2
 */
public class PredictiveModel {

    // 上下文 → 激活模式 → 频率
    private final Map<String, Map<String, Integer>> contextPatterns = new HashMap<>();

    // 模式转换概率
    private final Map<String, Map<String, Double>> transitionProbs = new HashMap<>();

    // 联想区引用（用于 Hebbian 预测）
    private final BrainRegion associationRegion;

    // 最近的模式（用于转移学习）
    private String lastPatternKey = null;
    private String lastContext = null;

    // 参数
    private double learningRate = 0.1;
    private double decayRate = 0.99;
    private int maxPatternsPerContext = 50;

    public PredictiveModel(BrainRegion associationRegion) {
        this.associationRegion = associationRegion;
    }

    /**
     * 预测给定上下文下可能激活的神经元
     */
    public Set<Integer> predict(String context) {
        if (context == null || context.isEmpty()) {
            return predictFromTransition();
        }

        return predictFromContext(context);
    }

    /**
     * 基于上下文预测
     */
    private Set<Integer> predictFromContext(String context) {
        Map<String, Integer> patterns = contextPatterns.get(context);
        if (patterns == null || patterns.isEmpty()) {
            return new HashSet<>();
        }

        // 找到频率最高的模式
        String bestPattern = null;
        int maxFreq = 0;
        for (Map.Entry<String, Integer> entry : patterns.entrySet()) {
            if (entry.getValue() > maxFreq) {
                maxFreq = entry.getValue();
                bestPattern = entry.getKey();
            }
        }

        if (bestPattern == null) {
            return new HashSet<>();
        }

        return keyToPattern(bestPattern);
    }

    /**
     * 基于转移概率预测
     */
    private Set<Integer> predictFromTransition() {
        if (lastPatternKey == null) {
            return new HashSet<>();
        }

        Map<String, Double> transitions = transitionProbs.get(lastPatternKey);
        if (transitions == null || transitions.isEmpty()) {
            return new HashSet<>();
        }

        // 找到概率最高的下一模式
        String bestNext = null;
        double maxProb = 0.0;
        for (Map.Entry<String, Double> entry : transitions.entrySet()) {
            if (entry.getValue() > maxProb) {
                maxProb = entry.getValue();
                bestNext = entry.getKey();
            }
        }

        if (bestNext == null || maxProb < 0.1) {
            return new HashSet<>();
        }

        return keyToPattern(bestNext);
    }

    /**
     * 学习新的上下文-模式关联
     */
    public void learn(String context, Set<Integer> pattern) {
        String patternKey = patternToKey(pattern);

        // 学习上下文关联
        if (context != null && !context.isEmpty()) {
            learnContextPattern(context, patternKey);
        }

        // 学习模式转移
        if (lastPatternKey != null) {
            learnTransition(lastPatternKey, patternKey);
        }

        // 更新历史
        lastPatternKey = patternKey;
        lastContext = context;
    }

    /**
     * 学习上下文-模式关联
     */
    private void learnContextPattern(String context, String patternKey) {
        contextPatterns.computeIfAbsent(context, k -> new HashMap<>());
        Map<String, Integer> patterns = contextPatterns.get(context);

        // 增加频率
        patterns.merge(patternKey, 1, Integer::sum);

        // 限制模式数量
        if (patterns.size() > maxPatternsPerContext) {
            prunePatterns(patterns);
        }
    }

    /**
     * 学习模式转移
     */
    private void learnTransition(String fromPattern, String toPattern) {
        transitionProbs.computeIfAbsent(fromPattern, k -> new HashMap<>());
        Map<String, Double> transitions = transitionProbs.get(fromPattern);

        // 增量学习
        double oldProb = transitions.getOrDefault(toPattern, 0.0);
        double newProb = oldProb + learningRate * (1.0 - oldProb);
        transitions.put(toPattern, newProb);

        // 归一化
        normalizeTransitions(transitions);

        // 衰减其他转移
        for (String key : transitions.keySet()) {
            if (!key.equals(toPattern)) {
                transitions.compute(key, (k, v) -> v * decayRate);
            }
        }
    }

    /**
     * 归一化转移概率
     */
    private void normalizeTransitions(Map<String, Double> transitions) {
        double sum = transitions.values().stream().mapToDouble(Double::doubleValue).sum();
        if (sum > 0) {
            for (String key : transitions.keySet()) {
                transitions.compute(key, (k, v) -> v / sum);
            }
        }
    }

    /**
     * 清理低频模式
     */
    private void prunePatterns(Map<String, Integer> patterns) {
        // 找到最低频率的模式并移除
        String minKey = null;
        int minFreq = Integer.MAX_VALUE;
        for (Map.Entry<String, Integer> entry : patterns.entrySet()) {
            if (entry.getValue() < minFreq) {
                minFreq = entry.getValue();
                minKey = entry.getKey();
            }
        }
        if (minKey != null) {
            patterns.remove(minKey);
        }
    }

    /**
     * 模式转字符串键
     */
    private String patternToKey(Set<Integer> pattern) {
        List<Integer> sorted = new ArrayList<>(pattern);
        Collections.sort(sorted);
        return sorted.toString();
    }

    /**
     * 字符串键转模式
     */
    private Set<Integer> keyToPattern(String key) {
        Set<Integer> pattern = new HashSet<>();
        // 解析 [1, 2, 3] 格式
        String content = key.substring(1, key.length() - 1);
        if (content.isEmpty()) {
            return pattern;
        }
        for (String part : content.split(",")) {
            try {
                pattern.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException e) {
                // 忽略解析错误
            }
        }
        return pattern;
    }

    /**
     * 计算预测准确率
     */
    public double evaluateAccuracy(String context, Set<Integer> actual) {
        Set<Integer> predicted = predict(context);

        if (predicted.isEmpty() && actual.isEmpty()) {
            return 1.0;
        }
        if (predicted.isEmpty() || actual.isEmpty()) {
            return 0.0;
        }

        // 交集 / 并集 (IoU)
        Set<Integer> intersection = new HashSet<>(predicted);
        intersection.retainAll(actual);

        Set<Integer> union = new HashSet<>(predicted);
        union.addAll(actual);

        return (double) intersection.size() / union.size();
    }

    /**
     * 获取模型统计
     */
    public String getStats() {
        int contextCount = contextPatterns.size();
        int transitionCount = transitionProbs.size();
        int totalPatterns = contextPatterns.values().stream()
                .mapToInt(Map::size).sum();

        return String.format("上下文: %d, 模式: %d, 转移: %d",
                contextCount, totalPatterns, transitionCount);
    }

    // ============ 配置 ============

    public void setLearningRate(double rate) {
        this.learningRate = rate;
    }

    public void setDecayRate(double rate) {
        this.decayRate = rate;
    }
}
