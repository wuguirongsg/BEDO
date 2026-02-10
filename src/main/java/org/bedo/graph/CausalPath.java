package org.bedo.graph;

import java.util.ArrayList;
import java.util.List;

/**
 * 因果路径 - 从原因到结果的推理链
 */
public class CausalPath {

    private final List<GraphNode> nodes;
    private final List<GraphRelation> relations;
    private double totalWeight;
    private double confidence;

    public CausalPath() {
        this.nodes = new ArrayList<>();
        this.relations = new ArrayList<>();
        this.totalWeight = 1.0;
        this.confidence = 1.0;
    }

    /**
     * 添加路径步骤
     */
    public void addStep(GraphNode node, GraphRelation relation) {
        if (nodes.isEmpty()) {
            nodes.add(relation.getSource());
        }
        nodes.add(node);
        relations.add(relation);

        // 累积权重和置信度
        totalWeight *= relation.getWeight();
        confidence *= relation.getConfidence();
    }

    /**
     * 获取路径长度
     */
    public int getLength() {
        return relations.size();
    }

    /**
     * 获取起点
     */
    public GraphNode getStart() {
        return nodes.isEmpty() ? null : nodes.get(0);
    }

    /**
     * 获取终点
     */
    public GraphNode getEnd() {
        return nodes.isEmpty() ? null : nodes.get(nodes.size() - 1);
    }

    /**
     * 获取总权重（正值表示促进，负值表示抑制）
     */
    public double getTotalWeight() {
        return totalWeight;
    }

    /**
     * 获取路径置信度
     */
    public double getConfidence() {
        return confidence;
    }

    /**
     * 获取综合评分（权重 × 置信度）
     */
    public double getScore() {
        return totalWeight * confidence;
    }

    public List<GraphNode> getNodes() {
        return nodes;
    }

    public List<GraphRelation> getRelations() {
        return relations;
    }

    @Override
    public String toString() {
        if (nodes.isEmpty()) {
            return "(empty path)";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nodes.size(); i++) {
            sb.append(nodes.get(i).getName());
            if (i < relations.size()) {
                sb.append(" -[").append(relations.get(i).getType()).append("]-> ");
            }
        }
        sb.append(String.format(" (weight=%.2f, conf=%.2f)", totalWeight, confidence));
        return sb.toString();
    }
}
