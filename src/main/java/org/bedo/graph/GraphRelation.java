package org.bedo.graph;

import java.util.HashMap;
import java.util.Map;

/**
 * 图关系 - 知识图谱中的边
 */
public class GraphRelation {

    private final GraphNode source;
    private final GraphNode target;
    private final String type;
    private Map<String, Object> properties;

    public GraphRelation(GraphNode source, GraphNode target, String type) {
        this.source = source;
        this.target = target;
        this.type = type;
        this.properties = new HashMap<>();
    }

    public GraphRelation(GraphNode source, GraphNode target, String type, Map<String, Object> properties) {
        this.source = source;
        this.target = target;
        this.type = type;
        this.properties = properties != null ? new HashMap<>(properties) : new HashMap<>();
    }

    // 常用关系类型
    public static final String TYPE_LEADS_TO = "LEADS_TO"; // 导致
    public static final String TYPE_CAUSES = "CAUSES"; // 引起
    public static final String TYPE_INHIBITS = "INHIBITS"; // 抑制
    public static final String TYPE_ENABLES = "ENABLES"; // 使能
    public static final String TYPE_REQUIRES = "REQUIRES"; // 需要
    public static final String TYPE_FOLLOWS = "FOLLOWS"; // 跟随
    public static final String TYPE_OPPOSES = "OPPOSES"; // 对立

    public GraphNode getSource() {
        return source;
    }

    public GraphNode getTarget() {
        return target;
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }

    public void setProperty(String key, Object value) {
        properties.put(key, value);
    }

    /**
     * 获取关系权重（正向促进为正，负向抑制为负）
     */
    public double getWeight() {
        Object weight = properties.get("weight");
        if (weight instanceof Number) {
            return ((Number) weight).doubleValue();
        }
        // 根据关系类型返回默认权重
        if (TYPE_INHIBITS.equals(type) || TYPE_OPPOSES.equals(type)) {
            return -1.0;
        }
        return 1.0;
    }

    /**
     * 获取关系置信度
     */
    public double getConfidence() {
        Object confidence = properties.get("confidence");
        if (confidence instanceof Number) {
            return ((Number) confidence).doubleValue();
        }
        return 1.0;
    }

    @Override
    public String toString() {
        return String.format("%s-[%s]->%s", source, type, target);
    }
}
