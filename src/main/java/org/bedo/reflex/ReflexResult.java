package org.bedo.reflex;

/**
 * 反射结果 - 封装反射尝试的结果
 */
public class ReflexResult {

    private final boolean confident; // 是否达到置信阈值
    private final String output; // 输出内容（如果成功）
    private final double confidence; // 输出置信度

    public ReflexResult(boolean confident, String output, double confidence) {
        this.confident = confident;
        this.output = output;
        this.confidence = confidence;
    }

    /**
     * 是否达到置信阈值（可以直接输出）
     */
    public boolean isConfident() {
        return confident;
    }

    /**
     * 获取输出内容
     */
    public String getOutput() {
        return output;
    }

    /**
     * 获取置信度
     */
    public double getConfidence() {
        return confidence;
    }

    @Override
    public String toString() {
        if (confident) {
            return String.format("ReflexResult[SUCCESS: '%s' (%.2f)]", output, confidence);
        } else {
            return String.format("ReflexResult[NEED_LLM (confidence=%.2f)]", confidence);
        }
    }
}
