package org.bedo.graph;

import java.util.*;

/**
 * 因果推理器 - 基于图谱的逻辑推断
 * 
 * 核心能力：
 * - 预测行动后果
 * - 分析结果原因
 * - 评估因果链强度
 */
public class CausalReasoner {

    private final KnowledgeGraph graph;

    // 推理参数
    private int maxSearchDepth = 5; // 最大搜索深度
    private double minPathConfidence = 0.3; // 最小路径置信度

    public CausalReasoner(KnowledgeGraph graph) {
        this.graph = graph;
    }

    /**
     * 预测事件的后果
     * 
     * @param eventName 触发事件
     * @return 可能的后果及其强度
     */
    public Map<String, Double> predictConsequences(String eventName) {
        Map<String, Double> consequences = new HashMap<>();

        try {
            // 获取直接后果
            List<GraphNode> directEffects = graph.getPossibleEffects(eventName);
            for (GraphNode effect : directEffects) {
                consequences.put(effect.getName(), 1.0);

                // 递归获取间接后果（降低强度）
                Map<String, Double> indirect = predictConsequences(effect.getName(), 2, 0.5);
                for (Map.Entry<String, Double> entry : indirect.entrySet()) {
                    consequences.merge(entry.getKey(), entry.getValue(), Double::sum);
                }
            }
        } catch (Exception e) {
            System.err.println(">>> [因果推理] 预测失败: " + e.getMessage());
        }

        return consequences;
    }

    /**
     * 递归预测（带深度限制）
     */
    private Map<String, Double> predictConsequences(String eventName, int depth, double decay) {
        Map<String, Double> consequences = new HashMap<>();

        if (depth <= 0) {
            return consequences;
        }

        try {
            List<GraphNode> effects = graph.getPossibleEffects(eventName);
            for (GraphNode effect : effects) {
                double strength = decay;
                consequences.merge(effect.getName(), strength, Double::sum);

                // 继续递归
                Map<String, Double> deeper = predictConsequences(effect.getName(), depth - 1, decay * 0.5);
                for (Map.Entry<String, Double> entry : deeper.entrySet()) {
                    consequences.merge(entry.getKey(), entry.getValue(), Double::sum);
                }
            }
        } catch (Exception e) {
            // 忽略深层错误
        }

        return consequences;
    }

    /**
     * 分析结果的可能原因
     * 
     * @param resultName 结果事件
     * @return 可能的原因及其权重
     */
    public Map<String, Double> analyzeCauses(String resultName) {
        Map<String, Double> causes = new HashMap<>();

        try {
            List<GraphNode> directCauses = graph.getPossibleCauses(resultName);
            for (GraphNode cause : directCauses) {
                causes.put(cause.getName(), 1.0);

                // 递归获取更深层原因
                analyzeCausesRecursive(cause.getName(), causes, 2, 0.5);
            }
        } catch (Exception e) {
            System.err.println(">>> [因果推理] 分析原因失败: " + e.getMessage());
        }

        return causes;
    }

    private void analyzeCausesRecursive(String eventName, Map<String, Double> causes, int depth, double decay) {
        if (depth <= 0)
            return;

        try {
            List<GraphNode> deeperCauses = graph.getPossibleCauses(eventName);
            for (GraphNode cause : deeperCauses) {
                causes.merge(cause.getName(), decay, Double::sum);
                analyzeCausesRecursive(cause.getName(), causes, depth - 1, decay * 0.5);
            }
        } catch (Exception e) {
            // 忽略
        }
    }

    /**
     * 评估因果链的整体强度
     * 
     * @param from 起始事件
     * @param to   目标事件
     * @return 因果链强度 (-1.0 ~ 1.0)
     */
    public double evaluateCausalStrength(String from, String to) {
        try {
            List<CausalPath> paths = graph.findCausalPaths(from, to, maxSearchDepth);

            if (paths.isEmpty()) {
                return 0.0;
            }

            // 综合所有路径的权重
            double totalScore = 0.0;
            for (CausalPath path : paths) {
                if (path.getConfidence() >= minPathConfidence) {
                    totalScore += path.getScore();
                }
            }

            // 归一化
            return Math.max(-1.0, Math.min(1.0, totalScore / paths.size()));

        } catch (Exception e) {
            System.err.println(">>> [因果推理] 评估失败: " + e.getMessage());
            return 0.0;
        }
    }

    /**
     * 检查两个事件是否互斥（一个发生会抑制另一个）
     */
    public boolean areMutuallyExclusive(String event1, String event2) {
        try {
            List<GraphRelation> relations1 = graph.getOutgoingRelations(
                    GraphNode.LABEL_EVENT, event1);

            for (GraphRelation rel : relations1) {
                if (rel.getTarget().getName().equals(event2) &&
                        (GraphRelation.TYPE_INHIBITS.equals(rel.getType()) ||
                                GraphRelation.TYPE_OPPOSES.equals(rel.getType()))) {
                    return true;
                }
            }

            // 反向检查
            List<GraphRelation> relations2 = graph.getOutgoingRelations(
                    GraphNode.LABEL_EVENT, event2);

            for (GraphRelation rel : relations2) {
                if (rel.getTarget().getName().equals(event1) &&
                        (GraphRelation.TYPE_INHIBITS.equals(rel.getType()) ||
                                GraphRelation.TYPE_OPPOSES.equals(rel.getType()))) {
                    return true;
                }
            }

        } catch (Exception e) {
            System.err.println(">>> [因果推理] 检查互斥失败: " + e.getMessage());
        }

        return false;
    }

    /**
     * 生成推理报告
     */
    public String generateReport(String eventName) {
        StringBuilder report = new StringBuilder();
        report.append("=== 因果推理报告: ").append(eventName).append(" ===\n\n");

        // 预测后果
        Map<String, Double> consequences = predictConsequences(eventName);
        report.append("【可能后果】\n");
        consequences.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(5)
                .forEach(e -> report.append(String.format("  - %s (强度: %.2f)\n", e.getKey(), e.getValue())));

        // 分析原因
        Map<String, Double> causes = analyzeCauses(eventName);
        report.append("\n【可能原因】\n");
        causes.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(5)
                .forEach(e -> report.append(String.format("  - %s (权重: %.2f)\n", e.getKey(), e.getValue())));

        return report.toString();
    }

    // ============ 配置 ============

    public void setMaxSearchDepth(int depth) {
        this.maxSearchDepth = depth;
    }

    public void setMinPathConfidence(double confidence) {
        this.minPathConfidence = confidence;
    }
}
