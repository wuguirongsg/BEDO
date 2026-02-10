package org.bedo.test;

import org.bedo.config.BEDOConfig;
import org.bedo.engine.CognitiveCore;

import java.util.*;

/**
 * BEDO 2.0 认知核心演示
 * 
 * 演示完整的认知流程：
 * 1. 文本输入 -> 语义编码 -> 神经处理 -> 输出翻译
 * 2. 知识图谱查询和因果推理
 * 3. 奖惩反馈和记忆固化
 */
public class CognitiveCoreDemo {

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║     BEDO 2.0 认知核心演示             ║");
        System.out.println("╚══════════════════════════════════════╝\n");

        CognitiveCore core = new CognitiveCore();

        try {
            // 检查是否有外部服务
            boolean hasExternalServices = checkExternalServices();

            if (hasExternalServices) {
                // 完整初始化
                core.initialize();
                runFullDemo(core);
            } else {
                // 仅 SNN 模式
                System.out.println(">>> 外部服务不可用，进入离线模式");
                core.initializeSNNOnly();
                runOfflineDemo(core);
            }

        } catch (Exception e) {
            System.err.println("初始化失败: " + e.getMessage());
            e.printStackTrace();

            // 回退到离线模式
            System.out.println("\n>>> 回退到离线模式...");
            core.initializeSNNOnly();
            runOfflineDemo(core);
        } finally {
            core.shutdown();
        }
    }

    /**
     * 检查外部服务是否可用
     */
    private static boolean checkExternalServices() {
        BEDOConfig config = BEDOConfig.getInstance();
        config.loadFromEnvironment();

        // 检查 Gemini API Key
        String apiKey = config.getGeminiApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            System.out.println("⚠ Gemini API Key 未配置");
            System.out.println("  设置环境变量: export GEMINI_API_KEY=your_key");
            return false;
        }

        return true;
    }

    /**
     * 完整演示（需要外部服务）
     */
    private static void runFullDemo(CognitiveCore core) throws Exception {
        System.out.println("\n=== 完整认知流程演示 ===\n");

        // 模拟对话
        String[] inputs = {
                "你好，今天天气怎么样？",
                "我感到有点饿了",
                "帮我分析一下这个问题"
        };

        for (String input : inputs) {
            System.out.println("【用户】" + input);

            String response = core.processText(input);
            System.out.println("【BEDO】" + response);

            // 模拟正面反馈
            core.reward(5.0);
            System.out.println("(+5 奖励)\n");

            // 短暂延迟
            Thread.sleep(500);
        }

        // 演示知识添加
        System.out.println("\n=== 知识图谱演示 ===");
        if (core.hasGraph()) {
            core.addKnowledge("饥饿", "进食", "LEADS_TO");
            core.addKnowledge("进食", "饱腹", "LEADS_TO");
            core.addKnowledge("饱腹", "满足", "LEADS_TO");

            String causality = core.queryCausality("饥饿", "满足");
            System.out.println(causality);
        } else {
            System.out.println("  知识图谱不可用");
        }

        printStatus(core);
    }

    /**
     * 离线演示（仅 SNN）
     */
    private static void runOfflineDemo(CognitiveCore core) {
        System.out.println("\n=== 离线模式演示（仅 SNN）===\n");

        // 直接使用神经电流
        for (int trial = 0; trial < 5; trial++) {
            Map<Integer, Double> inputs = generateRandomInputs(10);

            System.out.printf("试验 %d: 输入 %d 个神经元电流%n", trial + 1, inputs.size());

            Set<Integer> output = core.processRaw(inputs);

            System.out.printf("  执行层输出: %s%n", output.isEmpty() ? "(无)" : output);

            // 随机奖惩
            if (Math.random() > 0.5) {
                core.reward(10.0);
                System.out.println("  → 奖励 +10");
            } else {
                core.punish(5.0);
                System.out.println("  → 惩罚 -5");
            }

            System.out.println();
        }

        printStatus(core);
    }

    /**
     * 生成随机输入
     */
    private static Map<Integer, Double> generateRandomInputs(int count) {
        Map<Integer, Double> inputs = new HashMap<>();
        Random random = new Random();

        for (int i = 0; i < count; i++) {
            int neuronId = random.nextInt(64);
            double current = 5.0 + random.nextDouble() * 10.0;
            inputs.put(neuronId, current);
        }

        return inputs;
    }

    /**
     * 打印状态
     */
    private static void printStatus(CognitiveCore core) {
        System.out.println("\n=== 系统状态 ===");
        System.out.println("  Tick 数: " + core.getTickCount());
        System.out.println("  记忆模块: " + (core.hasMemory() ? "✓" : "✗"));
        System.out.println("  图谱模块: " + (core.hasGraph() ? "✓" : "✗"));
        System.out.println("  LLM 模块: " + (core.hasLLM() ? "✓" : "✗"));
        System.out.println("================\n");
    }
}
