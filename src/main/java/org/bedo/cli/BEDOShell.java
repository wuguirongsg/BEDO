package org.bedo.cli;

import org.bedo.config.BEDOConfig;
import org.bedo.core.BrainRegion;
import org.bedo.core.Neuron;
import org.bedo.core.Synapse;
import org.bedo.engine.BEDOSystem;
import org.bedo.engine.CognitiveCore;
import org.bedo.graph.KnowledgeGraph;
import org.bedo.memory.MemorySnapshot;
import org.bedo.memory.VectorStore;

import java.io.*;
import java.util.*;

/**
 * BEDO 交互式命令行界面
 * 
 * 功能：
 * - 与 BEDO 对话
 * - 查看系统状态（SNN、记忆、图谱）
 * - 给予奖惩反馈
 * - 手动添加知识
 */
public class BEDOShell {

    private final CognitiveCore core;
    private final BufferedReader reader;
    private final PrintStream out;

    private boolean running = true;
    private String lastInput = "";
    private String lastResponse = "";
    private double sessionReward = 0;
    private double sessionPunishment = 0;
    private int conversationCount = 0;

    // ANSI 颜色
    private static final String RESET = "\u001B[0m";
    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String BLUE = "\u001B[34m";
    private static final String PURPLE = "\u001B[35m";
    private static final String CYAN = "\u001B[36m";
    private static final String BOLD = "\u001B[1m";

    public BEDOShell() {
        this.core = new CognitiveCore();
        this.reader = new BufferedReader(new InputStreamReader(System.in));
        this.out = System.out;
    }

    public void start() {
        printBanner();

        try {
            // 初始化
            out.println(CYAN + ">>> 初始化 BEDO 认知系统..." + RESET);
            core.initialize();
            out.println(GREEN + ">>> 初始化完成！" + RESET);

        } catch (Exception e) {
            out.println(YELLOW + ">>> 完整模式初始化失败，进入离线模式" + RESET);
            out.println(YELLOW + "    原因: " + e.getMessage() + RESET);
            core.initializeSNNOnly();
        }

        printHelp();

        // 主循环
        while (running) {
            try {
                out.print("\n" + BOLD + "BEDO> " + RESET);
                String input = reader.readLine();

                if (input == null || input.trim().isEmpty()) {
                    continue;
                }

                processInput(input.trim());

            } catch (IOException e) {
                out.println(RED + "读取输入错误: " + e.getMessage() + RESET);
            }
        }

        // 关闭
        core.shutdown();
        out.println("\n" + CYAN + "再见！" + RESET);
    }

    private void processInput(String input) {
        // 命令处理
        if (input.startsWith("/")) {
            processCommand(input);
            return;
        }

        // 对话处理
        processChat(input);
    }

    private void processCommand(String input) {
        String[] parts = input.split("\\s+", 2);
        String cmd = parts[0].toLowerCase();
        String args = parts.length > 1 ? parts[1] : "";

        switch (cmd) {
            case "/help":
            case "/h":
                printHelp();
                break;

            case "/status":
            case "/s":
                printStatus();
                break;

            case "/neuron":
            case "/n":
                printNeuronStatus();
                break;

            case "/memory":
            case "/m":
                printMemoryStatus();
                break;

            case "/graph":
            case "/g":
                printGraphStatus();
                break;

            case "/synapse":
            case "/syn":
                printSynapseStatus();
                break;

            case "/reward":
            case "/r":
                giveReward(args);
                break;

            case "/punish":
            case "/p":
                givePunishment(args);
                break;

            case "/learn":
            case "/l":
                learnKnowledge(args);
                break;

            case "/dashboard":
            case "/d":
                printDashboard();
                break;

            case "/explore":
            case "/e":
                triggerExplore();
                break;

            case "/consolidate":
            case "/c":
                triggerConsolidate(args);
                break;

            case "/clear":
                clearScreen();
                break;

            case "/quit":
            case "/q":
            case "/exit":
                running = false;
                break;

            default:
                out.println(YELLOW + "未知命令: " + cmd + "，输入 /help 查看帮助" + RESET);
        }
    }

    private void processChat(String input) {
        lastInput = input;
        conversationCount++;

        try {
            out.println(CYAN + "思考中..." + RESET);

            String response = core.processText(input);
            lastResponse = response;

            out.println();
            out.println(BOLD + GREEN + "【BEDO】" + RESET + response);
            out.println();
            out.println(PURPLE + "(输入 /r 奖励, /p 惩罚, /d 查看面板)" + RESET);

        } catch (Exception e) {
            out.println(RED + "处理失败: " + e.getMessage() + RESET);

            // 回退到离线模式处理
            out.println(YELLOW + "尝试离线模式处理..." + RESET);
            Map<Integer, Double> currents = simpleEncode(input);
            Set<Integer> output = core.processRaw(currents);
            out.println(BOLD + GREEN + "【BEDO-离线】" + RESET + "神经输出: " + output);
        }
    }

    private void printBanner() {
        out.println();
        out.println(CYAN + "╔══════════════════════════════════════════════════════════╗" + RESET);
        out.println(
                CYAN + "║" + BOLD + "           BEDO 2.0 交互式认知系统                       " + RESET + CYAN + "║" + RESET);
        out.println(
                CYAN + "║" + RESET + "     Bio-Evolved Digital Organism - Cognitive Shell      " + CYAN + "║" + RESET);
        out.println(CYAN + "╚══════════════════════════════════════════════════════════╝" + RESET);
        out.println();
    }

    private void printHelp() {
        out.println();
        out.println(BOLD + "=== 命令帮助 ===" + RESET);
        out.println();
        out.println(YELLOW + "对话:" + RESET + " 直接输入文字即可与 BEDO 对话");
        out.println();
        out.println(YELLOW + "状态查看:" + RESET);
        out.println("  " + GREEN + "/status, /s" + RESET + "     - 显示系统概览");
        out.println("  " + GREEN + "/dashboard, /d" + RESET + "  - 显示完整健康面板");
        out.println("  " + GREEN + "/neuron, /n" + RESET + "     - 显示 SNN 神经元状态");
        out.println("  " + GREEN + "/synapse, /syn" + RESET + "  - 显示突触权重");
        out.println("  " + GREEN + "/memory, /m" + RESET + "     - 显示向量记忆库");
        out.println("  " + GREEN + "/graph, /g" + RESET + "      - 显示知识图谱");
        out.println();
        out.println(YELLOW + "反馈:" + RESET);
        out.println("  " + GREEN + "/reward [n], /r" + RESET + " - 奖励 (默认+5)");
        out.println("  " + GREEN + "/punish [n], /p" + RESET + " - 惩罚 (默认-5)");
        out.println();
        out.println(YELLOW + "自主学习:" + RESET);
        out.println("  " + GREEN + "/explore, /e" + RESET + "    - 触发自主探索 (基于好奇心话题)");
        out.println("  " + GREEN + "/consolidate [topic], /c" + RESET + " - 记忆巩固 (SNN 重播)");
        out.println();
        out.println(YELLOW + "知识:" + RESET);
        out.println("  " + GREEN + "/learn A->B" + RESET + "     - 添加知识关系 (例: /learn 饥饿->进食)");
        out.println();
        out.println(YELLOW + "其他:" + RESET);
        out.println("  " + GREEN + "/clear" + RESET + "          - 清屏");
        out.println("  " + GREEN + "/quit, /q" + RESET + "       - 退出");
        out.println();
    }

    private void printStatus() {
        out.println();
        out.println(BOLD + "=== 系统状态概览 ===" + RESET);
        out.println();
        out.println("  Tick 数:        " + core.getTickCount());
        out.println("  对话轮数:       " + conversationCount);
        out.println("  累计奖励:       " + GREEN + "+" + sessionReward + RESET);
        out.println("  累计惩罚:       " + RED + "-" + sessionPunishment + RESET);
        out.println();
        out.println("  记忆模块:       " + (core.hasMemory() ? GREEN + "✓ 在线" : RED + "✗ 离线") + RESET);
        out.println("  图谱模块:       " + (core.hasGraph() ? GREEN + "✓ 在线" : RED + "✗ 离线") + RESET);
        out.println("  LLM 模块:       " + (core.hasLLM() ? GREEN + "✓ 在线" : RED + "✗ 离线") + RESET);
        out.println();
    }

    private void printNeuronStatus() {
        BEDOSystem snn = core.getSNN();

        out.println();
        out.println(BOLD + "=== SNN 神经元状态 ===" + RESET);
        out.println();

        // 感知区
        printRegionStatus("感知区 (Sensory)", snn.getSensoryRegion());

        // 联想区
        printRegionStatus("联想区 (Association)", snn.getAssociationRegion());

        // 决策区
        printRegionStatus("决策区 (Executive)", snn.getExecutiveRegion());
    }

    private void printRegionStatus(String name, BrainRegion region) {
        out.println(YELLOW + "【" + name + "】" + RESET);
        out.println("  神经元数量: " + region.getNeuronCount());
        out.println("  平均活跃度: " + String.format("%.4f", region.getAverageActivity()));
        out.println("  上轮脉冲数: " + region.getLastTickSpikeCount());

        // 显示前5个神经元状态
        out.println("  神经元详情 (前5个):");
        for (int i = 0; i < Math.min(5, region.getNeuronCount()); i++) {
            Neuron neuron = region.getNeuron(i);
            String status = neuron.isFired() ? GREEN + "↑" : "·";
            out.println("    " + neuron.getId() + ": V=" +
                    String.format("%.3f", neuron.getVoltage()) +
                    " " + status + RESET);
        }
        out.println();
    }

    private void printSynapseStatus() {
        BEDOSystem snn = core.getSNN();
        List<Synapse> synapses = snn.getAllSynapses();

        out.println();
        out.println(BOLD + "=== 突触权重分布 ===" + RESET);
        out.println();
        out.println("  总突触数: " + synapses.size());

        // 统计权重分布
        double totalWeight = 0;
        double maxWeight = Double.MIN_VALUE;
        double minWeight = Double.MAX_VALUE;
        int strongCount = 0; // 权重 > 0.5
        int weakCount = 0; // 权重 < 0.1

        for (Synapse s : synapses) {
            double w = s.getWeight();
            totalWeight += w;
            maxWeight = Math.max(maxWeight, w);
            minWeight = Math.min(minWeight, w);
            if (w > 0.5)
                strongCount++;
            if (w < 0.1)
                weakCount++;
        }

        out.println("  平均权重: " + String.format("%.4f", totalWeight / synapses.size()));
        out.println("  最大权重: " + String.format("%.4f", maxWeight));
        out.println("  最小权重: " + String.format("%.4f", minWeight));
        out.println("  强突触 (>0.5): " + GREEN + strongCount + RESET);
        out.println("  弱突触 (<0.1): " + RED + weakCount + RESET);

        // 显示最强的5个突触
        out.println();
        out.println("  最强突触 TOP 5:");
        synapses.stream()
                .sorted((a, b) -> Double.compare(b.getWeight(), a.getWeight()))
                .limit(5)
                .forEach(s -> {
                    out.println("    " + s.getSource().getId() +
                            " → " + s.getTarget().getId() +
                            " : " + GREEN + String.format("%.4f", s.getWeight()) + RESET);
                });
        out.println();
    }

    private void printMemoryStatus() {
        out.println();
        out.println(BOLD + "=== 向量记忆库 ===" + RESET);
        out.println();

        if (!core.hasMemory()) {
            out.println(YELLOW + "  记忆模块未启用" + RESET);
            return;
        }

        try {
            // 通过反射获取 vectorStore
            java.lang.reflect.Field field = CognitiveCore.class.getDeclaredField("vectorStore");
            field.setAccessible(true);
            VectorStore store = (VectorStore) field.get(core);

            // 搜索最近的记忆
            float[] queryVector = new float[768];
            Arrays.fill(queryVector, 0.01f);
            List<MemorySnapshot> memories = store.searchNearest(queryVector, 0.0, 10);

            out.println("  记忆条目数: " + memories.size());
            out.println();

            for (int i = 0; i < memories.size(); i++) {
                MemorySnapshot m = memories.get(i);
                out.println("  " + (i + 1) + ". " + CYAN + m.getContextKey() + RESET);
                out.println("     强度: " + String.format("%.2f", m.getStrength()) +
                        "  正反馈: " + GREEN + m.getPositiveFeedbackCount() + RESET +
                        "  负反馈: " + RED + m.getNegativeFeedbackCount() + RESET);
            }

        } catch (Exception e) {
            out.println(RED + "  读取记忆失败: " + e.getMessage() + RESET);
        }
        out.println();
    }

    private void printGraphStatus() {
        out.println();
        out.println(BOLD + "=== 知识图谱 ===" + RESET);
        out.println();

        if (!core.hasGraph()) {
            out.println(YELLOW + "  图谱模块未启用" + RESET);
            return;
        }

        try {
            // 通过反射获取 knowledgeGraph
            java.lang.reflect.Field field = CognitiveCore.class.getDeclaredField("knowledgeGraph");
            field.setAccessible(true);
            KnowledgeGraph graph = (KnowledgeGraph) field.get(core);

            // 获取最近的节点和关系
            // 注：这里需要 KnowledgeGraph 接口支持相应方法
            out.println("  知识图谱已连接 (Neo4j)");
            out.println();
            out.println("  使用 Cypher 查看: MATCH (n)-[r]->(m) RETURN n,r,m LIMIT 20");
            out.println("  Neo4j Browser: http://localhost:7474");

        } catch (Exception e) {
            out.println(RED + "  读取图谱失败: " + e.getMessage() + RESET);
        }
        out.println();
    }

    private void printDashboard() {
        clearScreen();
        out.println();
        out.println(BOLD + CYAN + "╔════════════════════════════════════════════════════════════════╗" + RESET);
        out.println(BOLD + CYAN + "║                    BEDO 2.0 健康面板                           ║" + RESET);
        out.println(BOLD + CYAN + "╚════════════════════════════════════════════════════════════════╝" + RESET);
        out.println();

        // 模块状态
        out.println(BOLD + "【模块状态】" + RESET);
        out.println("┌─────────────┬─────────┬────────────────────────────────┐");
        out.println("│ 模块        │ 状态    │ 详情                           │");
        out.println("├─────────────┼─────────┼────────────────────────────────┤");
        out.printf("│ SNN 核心    │ %s   │ Tick: %-10d 脉冲: %-8d │%n",
                GREEN + "在线" + RESET, core.getTickCount(), core.getSNN().getTotalSpikes());
        out.printf("│ 向量记忆    │ %s   │ Milvus 连接                    │%n",
                core.hasMemory() ? GREEN + "在线" + RESET : RED + "离线" + RESET);
        out.printf("│ 知识图谱    │ %s   │ Neo4j 连接                     │%n",
                core.hasGraph() ? GREEN + "在线" + RESET : RED + "离线" + RESET);
        out.printf("│ LLM 外脑    │ %s   │ Gemini API                     │%n",
                core.hasLLM() ? GREEN + "在线" + RESET : RED + "离线" + RESET);
        out.println("└─────────────┴─────────┴────────────────────────────────┘");
        out.println();

        // SNN 概览
        BEDOSystem snn = core.getSNN();
        out.println(BOLD + "【SNN 神经网络】" + RESET);
        out.println("┌─────────────┬─────────┬─────────┬─────────┐");
        out.println("│ 脑区        │ 神经元  │ 活跃度  │ 脉冲    │");
        out.println("├─────────────┼─────────┼─────────┼─────────┤");
        BrainRegion sensory = snn.getSensoryRegion();
        BrainRegion assoc = snn.getAssociationRegion();
        BrainRegion exec = snn.getExecutiveRegion();
        out.printf("│ 感知区      │ %-7d │ %-7.4f │ %-7d │%n",
                sensory.getNeuronCount(), sensory.getAverageActivity(), sensory.getLastTickSpikeCount());
        out.printf("│ 联想区      │ %-7d │ %-7.4f │ %-7d │%n",
                assoc.getNeuronCount(), assoc.getAverageActivity(), assoc.getLastTickSpikeCount());
        out.printf("│ 决策区      │ %-7d │ %-7.4f │ %-7d │%n",
                exec.getNeuronCount(), exec.getAverageActivity(), exec.getLastTickSpikeCount());
        out.println("└─────────────┴─────────┴─────────┴─────────┘");
        out.println();

        // 突触统计
        List<Synapse> synapses = snn.getAllSynapses();
        double avgWeight = synapses.stream().mapToDouble(Synapse::getWeight).average().orElse(0);
        long strongSynapses = synapses.stream().filter(s -> s.getWeight() > 0.5).count();

        out.println(BOLD + "【突触学习】" + RESET);
        out.printf("  总突触: %d   平均权重: %.4f   强突触: %s%d%s%n",
                synapses.size(), avgWeight, GREEN, strongSynapses, RESET);
        out.println();

        // 会话统计
        out.println(BOLD + "【本次会话】" + RESET);
        out.printf("  对话轮数: %d   奖励: %s+%.1f%s   惩罚: %s-%.1f%s%n",
                conversationCount, GREEN, sessionReward, RESET, RED, sessionPunishment, RESET);
        out.println();

        // 最近对话
        if (!lastInput.isEmpty()) {
            out.println(BOLD + "【最近对话】" + RESET);
            out.println("  用户: " + lastInput);
            out.println(
                    "  BEDO: " + (lastResponse.length() > 50 ? lastResponse.substring(0, 50) + "..." : lastResponse));
        }
        out.println();
    }

    private void giveReward(String args) {
        double amount = 5.0;
        if (!args.isEmpty()) {
            try {
                amount = Double.parseDouble(args);
            } catch (NumberFormatException e) {
                out.println(RED + "无效的数值: " + args + RESET);
                return;
            }
        }

        core.reward(amount);
        sessionReward += amount;
        out.println(GREEN + ">>> 奖励 +" + amount + " (触发 STDP 强化)" + RESET);

        // 触发潜意识强化学习
        if (!lastInput.isEmpty() && !lastResponse.isEmpty() && amount > 0) {
            core.reinforceInteraction(lastInput, lastResponse, amount);
        }
    }

    private void givePunishment(String args) {
        double amount = 5.0;
        if (!args.isEmpty()) {
            try {
                amount = Double.parseDouble(args);
            } catch (NumberFormatException e) {
                out.println(RED + "无效的数值: " + args + RESET);
                return;
            }
        }

        core.punish(amount);
        sessionPunishment += amount;
        out.println(RED + ">>> 惩罚 -" + amount + " (触发 STDP 削弱)" + RESET);
    }

    private void learnKnowledge(String args) {
        if (!args.contains("->")) {
            out.println(YELLOW + "格式: /learn 概念A->概念B (例: /learn 饥饿->进食)" + RESET);
            return;
        }

        String[] parts = args.split("->");
        if (parts.length != 2) {
            out.println(RED + "格式错误" + RESET);
            return;
        }

        String from = parts[0].trim();
        String to = parts[1].trim();

        if (!core.hasGraph()) {
            out.println(YELLOW + "知识图谱未启用" + RESET);
            return;
        }

        try {
            core.addKnowledge(from, to, "LEADS_TO");
            out.println(GREEN + ">>> 已学习: " + from + " → " + to + RESET);
        } catch (Exception e) {
            out.println(RED + "学习失败: " + e.getMessage() + RESET);
        }
    }

    private void triggerExplore() {
        out.println(CYAN + ">>> [自主探索] 触发中..." + RESET);
        boolean success = core.exploreAutonomously();
        if (success) {
            out.println(GREEN + ">>> [自主探索] 完成！" + RESET);
        } else {
            out.println(YELLOW + ">>> [自主探索] 暂无待探索话题，请先进行一些对话" + RESET);
        }
    }

    private void triggerConsolidate(String args) {
        out.println(CYAN + ">>> [记忆巩固] 触发中..." + RESET);
        int count;
        if (args != null && !args.isEmpty()) {
            count = core.consolidateMemories(args);
            out.println(GREEN + ">>> [记忆巩固] 完成！巩固了 " + count + " 条与 \"" + args + "\" 相关的记忆" + RESET);
        } else {
            count = core.consolidateMemories(null);
            out.println(GREEN + ">>> [记忆巩固] 完成！巩固了 " + count + " 条高价值记忆" + RESET);
        }
    }

    private void clearScreen() {
        out.print("\033[H\033[2J");
        out.flush();
    }

    private Map<Integer, Double> simpleEncode(String text) {
        Map<Integer, Double> currents = new HashMap<>();
        for (int i = 0; i < text.length(); i++) {
            int neuronIndex = text.charAt(i) % 64;
            currents.merge(neuronIndex, 1.0, Double::sum);
        }
        return currents;
    }

    public static void main(String[] args) {
        new BEDOShell().start();
    }
}
