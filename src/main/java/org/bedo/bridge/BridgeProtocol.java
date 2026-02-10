package org.bedo.bridge;

import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.engine.BEDOSystem;

import java.util.HashMap;
import java.util.Map;

/**
 * SNN-LLM 桥接协议 - 脉冲网络与语言模型的通信
 * 
 * 实现两个认知层次之间的双向通信：
 * - 上行通道：将 SNN 的脉冲状态转化为 LLM 可理解的语义上下文
 * - 下行通道：将 LLM 的分析结果转化为 SNN 的多巴胺反馈
 * 
 * 核心架构：
 * ┌─────────┐ ┌──────────────┐ ┌─────────┐
 * │ SNN │◄──►│ BridgeProtocol│◄──►│ LLM │
 * │(本能层)│ └──────────────┘ │(理性层)│
 * └─────────┘ └─────────┘
 */
public class BridgeProtocol {

    private final BEDOSystem bedoSystem;
    private final LimbicSystem limbicSystem;

    // LLM 接口（需要外部实现）
    private LLMInterface llmInterface;

    // 配置
    private boolean enableAutoInvoke = true;

    /**
     * 创建桥接协议
     */
    public BridgeProtocol(BEDOSystem bedoSystem) {
        this.bedoSystem = bedoSystem;
        this.limbicSystem = new LimbicSystem(bedoSystem);
    }

    /**
     * 创建桥接协议（带 LLM 接口）
     */
    public BridgeProtocol(BEDOSystem bedoSystem, LLMInterface llmInterface) {
        this(bedoSystem);
        this.llmInterface = llmInterface;
    }

    /**
     * 处理一个周期 - 协调 SNN 和 LLM
     * 
     * @param inputContext 当前输入的上下文
     * @param uncertainty  不确定性评估
     * @return 处理结果
     */
    public ProcessingResult process(String inputContext, double uncertainty) {
        ProcessingResult result = new ProcessingResult();

        // 1. 更新边缘系统状态
        limbicSystem.update(uncertainty);

        // 2. 检查是否需要 LLM 介入
        if (enableAutoInvoke && limbicSystem.shouldInvokeLLM()) {
            result.llmInvoked = true;
            result.llmContext = buildLLMContext(inputContext);

            if (llmInterface != null) {
                // 调用 LLM
                String llmResponse = llmInterface.analyze(result.llmContext);
                result.llmResponse = llmResponse;

                // 解析 LLM 响应并反馈给 SNN
                processLLMResponse(llmResponse);
            }

            limbicSystem.recordLLMCall();
        }

        // 3. 记录状态
        result.anxietyLevel = limbicSystem.getAnxietyLevel();
        result.satisfactionLevel = limbicSystem.getSatisfactionLevel();
        result.arousalLevel = limbicSystem.getArousalLevel();
        result.emotionalContext = limbicSystem.getEmotionalContext();

        return result;
    }

    /**
     * 构建 LLM 上下文 - 将 SNN 状态转化为语义描述
     */
    public String buildLLMContext(String inputContext) {
        StringBuilder context = new StringBuilder();

        context.append("=== BEDO 神经状态报告 ===\n\n");

        // 1. 基本状态
        context.append("## 系统状态\n");
        context.append(String.format("- 当前 Tick: %d\n", bedoSystem.getCurrentTick()));
        context.append(String.format("- 能量水平: %.1f%%\n", bedoSystem.getMetabolism().getEnergyPercentage()));
        context.append(String.format("- %s\n\n", limbicSystem.getEmotionalContext()));

        // 2. 脑区活动
        context.append("## 神经活动\n");
        BrainRegion sensory = bedoSystem.getSensoryRegion();
        BrainRegion association = bedoSystem.getAssociationRegion();
        BrainRegion executive = bedoSystem.getExecutiveRegion();

        context.append(String.format("- 感知区: 活跃度 %.2f, 最近脉冲 %d\n",
                sensory.getAverageActivity(), sensory.getLastTickSpikeCount()));
        context.append(String.format("- 关联区: 活跃度 %.2f, 最近脉冲 %d\n",
                association.getAverageActivity(), association.getLastTickSpikeCount()));
        context.append(String.format("- 决策区: 活跃度 %.2f, 最近脉冲 %d\n\n",
                executive.getAverageActivity(), executive.getLastTickSpikeCount()));

        // 3. 活跃神经元快照
        context.append("## 活跃神经元\n");
        for (Neuron n : sensory.getNeurons()) {
            if (n.isFired()) {
                context.append(String.format("- [感知] %s 放电\n", n.getId()));
            }
        }
        for (Neuron n : executive.getNeurons()) {
            if (n.isFired()) {
                context.append(String.format("- [决策] %s 放电\n", n.getId()));
            }
        }
        context.append("\n");

        // 4. 当前输入上下文
        if (inputContext != null && !inputContext.isEmpty()) {
            context.append("## 当前输入\n");
            context.append(inputContext);
            context.append("\n\n");
        }

        // 5. 请求
        context.append("## 请求\n");
        context.append("基于以上神经状态，请分析当前情况并提供建议：\n");
        context.append("1. 当前的焦虑是否合理？\n");
        context.append("2. 应该采取什么行动？\n");
        context.append("3. 对这个事件的风险评估（0-10）\n");

        return context.toString();
    }

    /**
     * 处理 LLM 响应 - 将语义分析转化为神经反馈
     */
    public void processLLMResponse(String response) {
        if (response == null || response.isEmpty()) {
            return;
        }

        // 简单的响应解析（实际应用中可以更复杂）
        String lower = response.toLowerCase();

        // 根据 LLM 的评估给予反馈
        if (lower.contains("高风险") || lower.contains("high risk") || lower.contains("危险")) {
            // LLM 确认是高风险 -> 给予正向反馈（SNN 的警觉是对的）
            bedoSystem.reward(10.0);
            limbicSystem.receiveStimulus(0.3, false);
        } else if (lower.contains("低风险") || lower.contains("low risk") || lower.contains("安全")) {
            // LLM 认为风险较低
            if (bedoSystem.getExecutiveActivity() > 0.5) {
                // 如果 SNN 高度警觉但 LLM 认为安全 -> 轻微负反馈
                bedoSystem.punish(3.0);
            }
            limbicSystem.receiveStimulus(0.2, false);
        }

        // 如果 LLM 提供了具体的风险评分
        int riskScore = extractRiskScore(response);
        if (riskScore >= 0) {
            if (riskScore >= 7 && bedoSystem.isExecutiveTriggered()) {
                bedoSystem.reward(riskScore * 2);
            } else if (riskScore <= 3 && !bedoSystem.isExecutiveTriggered()) {
                bedoSystem.reward(5);
            }
        }
    }

    /**
     * 从响应中提取风险评分
     */
    private int extractRiskScore(String response) {
        // 简单的模式匹配
        String[] patterns = { "风险评估：", "风险评分：", "risk:", "评分：" };
        for (String pattern : patterns) {
            int idx = response.toLowerCase().indexOf(pattern.toLowerCase());
            if (idx >= 0) {
                String after = response.substring(idx + pattern.length()).trim();
                if (!after.isEmpty() && Character.isDigit(after.charAt(0))) {
                    return Integer.parseInt(after.substring(0, 1));
                }
            }
        }
        return -1; // 未找到
    }

    /**
     * 手动触发 LLM 调用
     */
    public String invokeLLM(String inputContext) {
        if (llmInterface == null) {
            return "LLM 接口未配置";
        }

        String context = buildLLMContext(inputContext);
        String response = llmInterface.analyze(context);
        processLLMResponse(response);
        limbicSystem.recordLLMCall();

        return response;
    }

    // ============ Getters & Setters ============

    public LimbicSystem getLimbicSystem() {
        return limbicSystem;
    }

    public void setLLMInterface(LLMInterface llmInterface) {
        this.llmInterface = llmInterface;
    }

    public void setEnableAutoInvoke(boolean enable) {
        this.enableAutoInvoke = enable;
    }

    /**
     * 处理结果
     */
    public static class ProcessingResult {
        public boolean llmInvoked = false;
        public String llmContext;
        public String llmResponse;
        public double anxietyLevel;
        public double satisfactionLevel;
        public double arousalLevel;
        public String emotionalContext;

        @Override
        public String toString() {
            return String.format("ProcessingResult[llmInvoked=%b, anxiety=%.2f, satisfaction=%.2f]",
                    llmInvoked, anxietyLevel, satisfactionLevel);
        }
    }

    /**
     * LLM 接口（需要外部实现）
     */
    public interface LLMInterface {
        /**
         * 分析上下文并返回响应
         */
        String analyze(String context);
    }
}
