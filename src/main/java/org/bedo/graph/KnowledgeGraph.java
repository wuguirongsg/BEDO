package org.bedo.graph;

import java.util.List;
import java.util.Map;

/**
 * 知识图谱接口 - 语义皮层的抽象
 * 
 * 定义图数据库的基本操作：
 * - 实体（节点）管理
 * - 关系（边）管理
 * - 因果推理查询
 * - 逻辑校验
 */
public interface KnowledgeGraph {

    /**
     * 初始化连接
     */
    void initialize() throws Exception;

    // ============ 节点操作 ============

    /**
     * 创建或更新节点
     * 
     * @param label      节点标签（如 "Event", "Action", "Concept"）
     * @param name       节点名称
     * @param properties 节点属性
     */
    void upsertNode(String label, String name, Map<String, Object> properties) throws Exception;

    /**
     * 获取节点
     */
    GraphNode getNode(String label, String name) throws Exception;

    /**
     * 删除节点
     */
    void deleteNode(String label, String name) throws Exception;

    // ============ 关系操作 ============

    /**
     * 创建关系
     * 
     * @param fromLabel  起始节点标签
     * @param fromName   起始节点名称
     * @param toLabel    目标节点标签
     * @param toName     目标节点名称
     * @param relType    关系类型（如 "LEADS_TO", "CAUSES", "INHIBITS"）
     * @param properties 关系属性（如权重、置信度）
     */
    void createRelation(String fromLabel, String fromName,
            String toLabel, String toName,
            String relType, Map<String, Object> properties) throws Exception;

    /**
     * 便捷方法：添加简单关系
     */
    default void addRelation(String from, String to, String relType) throws Exception {
        createRelation("Entity", from, "Entity", to, relType, null);
    }

    /**
     * 获取节点的所有出边关系
     */
    List<GraphRelation> getOutgoingRelations(String label, String name) throws Exception;

    /**
     * 获取节点的所有入边关系
     */
    List<GraphRelation> getIncomingRelations(String label, String name) throws Exception;

    // ============ 因果推理 ============

    /**
     * 查询因果路径
     * 
     * @param fromName 起始事件/概念
     * @param toName   目标事件/概念
     * @param maxDepth 最大搜索深度
     * @return 因果链路径
     */
    List<CausalPath> findCausalPaths(String fromName, String toName, int maxDepth) throws Exception;

    /**
     * 检查两个概念之间是否存在因果关系
     */
    boolean hasCausalLink(String fromName, String toName) throws Exception;

    /**
     * 获取事件的可能后果
     */
    List<GraphNode> getPossibleEffects(String eventName) throws Exception;

    /**
     * 获取事件的可能原因
     */
    List<GraphNode> getPossibleCauses(String eventName) throws Exception;

    // ============ 逻辑校验 ============

    /**
     * 检查动作在给定上下文中是否合理
     * 
     * @param context 当前上下文（事件/场景）
     * @param action  待执行的动作
     * @return 合理性评分 (-1.0 ~ 1.0)
     */
    double validateAction(String context, String action) throws Exception;

    // ============ 统计 ============

    /**
     * 获取节点数量
     */
    long getNodeCount() throws Exception;

    /**
     * 获取关系数量
     */
    long getRelationCount() throws Exception;

    /**
     * 关闭连接
     */
    void close();
}
