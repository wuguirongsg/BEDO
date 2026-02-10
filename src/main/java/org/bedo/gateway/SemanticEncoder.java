package org.bedo.gateway;

import java.util.HashMap;
import java.util.Map;

/**
 * 语义编码器 - 将文本转化为神经脉冲特征
 * 
 * 负责将语言符号转换为神经元能理解的"电流脉冲"：
 * - 关键词检测与权重
 * - 情感分析编码
 * - 时序特征提取
 * 
 * 这是 SNN-LLM 桥接的基础组件
 */
public class SemanticEncoder {

    // 关键词权重表
    private static final Map<String, Double> KEYWORD_WEIGHTS = new HashMap<>();

    // 情感极性词
    private static final Map<String, Double> SENTIMENT_WORDS = new HashMap<>();

    static {
        // 风险关键词（高电流）
        KEYWORD_WEIGHTS.put("投诉", 2.0);
        KEYWORD_WEIGHTS.put("退款", 2.0);
        KEYWORD_WEIGHTS.put("差评", 1.8);
        KEYWORD_WEIGHTS.put("骗子", 2.5);
        KEYWORD_WEIGHTS.put("消协", 2.2);
        KEYWORD_WEIGHTS.put("延迟", 1.5);
        KEYWORD_WEIGHTS.put("破损", 1.6);
        KEYWORD_WEIGHTS.put("假货", 2.0);
        KEYWORD_WEIGHTS.put("complaint", 2.0);
        KEYWORD_WEIGHTS.put("refund", 2.0);
        KEYWORD_WEIGHTS.put("scam", 2.5);

        // 正面关键词（低电流）
        KEYWORD_WEIGHTS.put("满意", -0.5);
        KEYWORD_WEIGHTS.put("好评", -0.5);
        KEYWORD_WEIGHTS.put("谢谢", -0.3);
        KEYWORD_WEIGHTS.put("很好", -0.4);
        KEYWORD_WEIGHTS.put("excellent", -0.5);
        KEYWORD_WEIGHTS.put("good", -0.3);

        // 情感极性词
        SENTIMENT_WORDS.put("愤怒", 1.5);
        SENTIMENT_WORDS.put("生气", 1.3);
        SENTIMENT_WORDS.put("失望", 1.0);
        SENTIMENT_WORDS.put("不满", 1.2);
        SENTIMENT_WORDS.put("开心", -0.5);
        SENTIMENT_WORDS.put("满意", -0.5);
        SENTIMENT_WORDS.put("感谢", -0.4);
        SENTIMENT_WORDS.put("angry", 1.5);
        SENTIMENT_WORDS.put("happy", -0.5);
    }

    /**
     * 将文本编码为神经脉冲特征
     * 
     * @param text 输入文本
     * @return 特征映射 (特征名 -> 值)
     */
    public static Map<String, Object> toFeatures(String text) {
        Map<String, Object> features = new HashMap<>();

        if (text == null || text.isEmpty()) {
            features.put("text_length", 0);
            features.put("keyword_score", 0.0);
            features.put("sentiment", 0.0);
            return features;
        }

        String lower = text.toLowerCase();

        // 1. 基础特征
        features.put("text_length", text.length());

        // 2. 关键词评分
        double keywordScore = 0;
        for (Map.Entry<String, Double> entry : KEYWORD_WEIGHTS.entrySet()) {
            if (lower.contains(entry.getKey().toLowerCase())) {
                keywordScore += entry.getValue();
            }
        }
        features.put("keyword_score", keywordScore);

        // 3. 情感评分
        double sentiment = 0;
        for (Map.Entry<String, Double> entry : SENTIMENT_WORDS.entrySet()) {
            if (lower.contains(entry.getKey().toLowerCase())) {
                sentiment += entry.getValue();
            }
        }
        features.put("sentiment", sentiment);

        // 4. 紧急程度（感叹号、问号数量）
        int urgency = 0;
        for (char c : text.toCharArray()) {
            if (c == '!' || c == '！' || c == '?' || c == '？') {
                urgency++;
            }
        }
        features.put("urgency", urgency);

        // 5. 是否包含数字（可能涉及金额）
        boolean hasNumber = text.matches(".*\\d+.*");
        features.put("has_amount", hasNumber);

        return features;
    }

    /**
     * 将特征直接转化为电流映射
     * 
     * @param text 输入文本
     * @return 神经元索引 -> 电流值
     */
    public static Map<Integer, Double> toCurrents(String text) {
        Map<String, Object> features = toFeatures(text);
        Map<Integer, Double> currents = new HashMap<>();

        // 特征0：基于关键词的风险电流
        double keywordScore = (Double) features.getOrDefault("keyword_score", 0.0);
        if (Math.abs(keywordScore) > 0.1) {
            currents.put(0, keywordScore);
        }

        // 特征1：情感电流
        double sentiment = (Double) features.getOrDefault("sentiment", 0.0);
        if (Math.abs(sentiment) > 0.1) {
            currents.put(1, sentiment);
        }

        // 特征2：紧急程度电流
        int urgency = (Integer) features.getOrDefault("urgency", 0);
        if (urgency > 0) {
            currents.put(2, urgency * 0.5);
        }

        // 特征3：金额相关电流
        boolean hasAmount = (Boolean) features.getOrDefault("has_amount", false);
        if (hasAmount) {
            currents.put(3, 1.0);
        }

        return currents;
    }

    /**
     * 计算文本的综合风险评分
     */
    public static double calculateRiskScore(String text) {
        Map<String, Object> features = toFeatures(text);

        double keywordScore = (Double) features.getOrDefault("keyword_score", 0.0);
        double sentiment = (Double) features.getOrDefault("sentiment", 0.0);
        int urgency = (Integer) features.getOrDefault("urgency", 0);

        return keywordScore + sentiment + urgency * 0.3;
    }

    /**
     * 添加自定义关键词
     */
    public static void addKeyword(String keyword, double weight) {
        KEYWORD_WEIGHTS.put(keyword.toLowerCase(), weight);
    }

    /**
     * 添加自定义情感词
     */
    public static void addSentimentWord(String word, double polarity) {
        SENTIMENT_WORDS.put(word.toLowerCase(), polarity);
    }
}
