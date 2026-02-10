package org.bedo.graph;

import java.util.HashMap;
import java.util.Map;

/**
 * 图节点 - 知识图谱中的实体
 */
public class GraphNode {

    private final String label;
    private final String name;
    private Map<String, Object> properties;

    public GraphNode(String label, String name) {
        this.label = label;
        this.name = name;
        this.properties = new HashMap<>();
    }

    public GraphNode(String label, String name, Map<String, Object> properties) {
        this.label = label;
        this.name = name;
        this.properties = properties != null ? new HashMap<>(properties) : new HashMap<>();
    }

    // 常用节点标签
    public static final String LABEL_EVENT = "Event"; // 事件
    public static final String LABEL_ACTION = "Action"; // 动作
    public static final String LABEL_CONCEPT = "Concept"; // 概念
    public static final String LABEL_EMOTION = "Emotion"; // 情感
    public static final String LABEL_ENTITY = "Entity"; // 实体

    public String getLabel() {
        return label;
    }

    public String getName() {
        return name;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }

    public void setProperty(String key, Object value) {
        properties.put(key, value);
    }

    public Object getProperty(String key) {
        return properties.get(key);
    }

    public double getPropertyAsDouble(String key, double defaultValue) {
        Object value = properties.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return defaultValue;
    }

    @Override
    public String toString() {
        return String.format("(%s:%s)", label, name);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null || getClass() != obj.getClass())
            return false;
        GraphNode node = (GraphNode) obj;
        return label.equals(node.label) && name.equals(node.name);
    }

    @Override
    public int hashCode() {
        return 31 * label.hashCode() + name.hashCode();
    }
}
