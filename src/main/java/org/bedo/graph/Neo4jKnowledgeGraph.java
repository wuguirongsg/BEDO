package org.bedo.graph;

import org.neo4j.driver.*;
import org.neo4j.driver.Record;

import java.util.*;

/**
 * Neo4j 知识图谱实现 - BEDO 的语义皮层
 * 
 * 使用 Neo4j 图数据库存储和查询知识：
 * - 因果关系推理
 * - 逻辑约束校验
 * - 语义关联查询
 */
public class Neo4jKnowledgeGraph implements KnowledgeGraph {

    private final String uri;
    private final String username;
    private final String password;

    private Driver driver;

    /**
     * 创建 Neo4j 知识图谱
     */
    public Neo4jKnowledgeGraph(String uri, String username, String password) {
        this.uri = uri;
        this.username = username;
        this.password = password;
    }

    /**
     * 使用默认配置创建
     */
    public Neo4jKnowledgeGraph() {
        this("bolt://localhost:7687", "neo4j", "12345678");
    }

    @Override
    public void initialize() throws Exception {
        System.out.println(">>> [语义皮层] 连接 Neo4j: " + uri);

        driver = GraphDatabase.driver(uri, AuthTokens.basic(username, password));

        // 验证连接
        try (Session session = driver.session()) {
            session.run("RETURN 1");
            System.out.println(">>> [语义皮层] 连接成功");
        }

        // 创建索引（加速查询）
        createIndexes();

        System.out.println(">>> [语义皮层] 初始化完成");
    }

    /**
     * 创建必要的索引
     */
    private void createIndexes() {
        try (Session session = driver.session()) {
            // 为常用标签创建索引
            String[] labels = { GraphNode.LABEL_EVENT, GraphNode.LABEL_ACTION,
                    GraphNode.LABEL_CONCEPT, GraphNode.LABEL_ENTITY };

            for (String label : labels) {
                try {
                    session.run(String.format(
                            "CREATE INDEX IF NOT EXISTS FOR (n:%s) ON (n.name)", label));
                } catch (Exception e) {
                    // 索引可能已存在，忽略
                }
            }
        }
    }

    @Override
    public void upsertNode(String label, String name, Map<String, Object> properties) throws Exception {
        try (Session session = driver.session()) {
            Map<String, Object> params = new HashMap<>();
            params.put("name", name);
            params.put("props", properties != null ? properties : new HashMap<>());

            String cypher = String.format(
                    "MERGE (n:%s {name: $name}) " +
                            "ON CREATE SET n += $props, n.createdAt = timestamp() " +
                            "ON MATCH SET n += $props, n.updatedAt = timestamp()",
                    label);

            session.run(cypher, params);
        }
    }

    @Override
    public GraphNode getNode(String label, String name) throws Exception {
        try (Session session = driver.session()) {
            String cypher = String.format(
                    "MATCH (n:%s {name: $name}) RETURN n", label);

            Result result = session.run(cypher, Values.parameters("name", name));

            if (result.hasNext()) {
                Record record = result.next();
                org.neo4j.driver.types.Node neo4jNode = record.get("n").asNode();
                Map<String, Object> props = neo4jNode.asMap();
                return new GraphNode(label, name, new HashMap<>(props));
            }
        }
        return null;
    }

    @Override
    public void deleteNode(String label, String name) throws Exception {
        try (Session session = driver.session()) {
            String cypher = String.format(
                    "MATCH (n:%s {name: $name}) DETACH DELETE n", label);
            session.run(cypher, Values.parameters("name", name));
        }
    }

    @Override
    public void createRelation(String fromLabel, String fromName,
            String toLabel, String toName,
            String relType, Map<String, Object> properties) throws Exception {
        try (Session session = driver.session()) {
            Map<String, Object> params = new HashMap<>();
            params.put("fromName", fromName);
            params.put("toName", toName);
            params.put("props", properties != null ? properties : new HashMap<>());

            String cypher = String.format(
                    "MATCH (a:%s {name: $fromName}), (b:%s {name: $toName}) " +
                            "MERGE (a)-[r:%s]->(b) " +
                            "ON CREATE SET r = $props, r.createdAt = timestamp() " +
                            "ON MATCH SET r += $props",
                    fromLabel, toLabel, relType);

            session.run(cypher, params);
        }
    }

    @Override
    public List<GraphRelation> getOutgoingRelations(String label, String name) throws Exception {
        List<GraphRelation> relations = new ArrayList<>();

        try (Session session = driver.session()) {
            String cypher = String.format(
                    "MATCH (a:%s {name: $name})-[r]->(b) " +
                            "RETURN a, type(r) as relType, properties(r) as relProps, b, labels(b)[0] as bLabel",
                    label);

            Result result = session.run(cypher, Values.parameters("name", name));

            while (result.hasNext()) {
                Record record = result.next();
                GraphNode source = new GraphNode(label, name);
                GraphNode target = new GraphNode(
                        record.get("bLabel").asString(),
                        record.get("b").get("name").asString());
                String relType = record.get("relType").asString();
                Map<String, Object> relProps = record.get("relProps").asMap();

                relations.add(new GraphRelation(source, target, relType, new HashMap<>(relProps)));
            }
        }

        return relations;
    }

    @Override
    public List<GraphRelation> getIncomingRelations(String label, String name) throws Exception {
        List<GraphRelation> relations = new ArrayList<>();

        try (Session session = driver.session()) {
            String cypher = String.format(
                    "MATCH (a)-[r]->(b:%s {name: $name}) " +
                            "RETURN a, labels(a)[0] as aLabel, type(r) as relType, properties(r) as relProps, b",
                    label);

            Result result = session.run(cypher, Values.parameters("name", name));

            while (result.hasNext()) {
                Record record = result.next();
                GraphNode source = new GraphNode(
                        record.get("aLabel").asString(),
                        record.get("a").get("name").asString());
                GraphNode target = new GraphNode(label, name);
                String relType = record.get("relType").asString();
                Map<String, Object> relProps = record.get("relProps").asMap();

                relations.add(new GraphRelation(source, target, relType, new HashMap<>(relProps)));
            }
        }

        return relations;
    }

    @Override
    public List<CausalPath> findCausalPaths(String fromName, String toName, int maxDepth) throws Exception {
        List<CausalPath> paths = new ArrayList<>();

        try (Session session = driver.session()) {
            // 使用可变长度路径查询
            String cypher = String.format(
                    "MATCH path = (a {name: $from})-[*1..%d]->(b {name: $to}) " +
                            "RETURN path LIMIT 10",
                    maxDepth);

            Result result = session.run(cypher,
                    Values.parameters("from", fromName, "to", toName));

            while (result.hasNext()) {
                Record record = result.next();
                org.neo4j.driver.types.Path neo4jPath = record.get("path").asPath();

                CausalPath causalPath = new CausalPath();
                GraphNode prevNode = null;

                for (org.neo4j.driver.types.Node node : neo4jPath.nodes()) {
                    String nodeName = node.get("name").asString();
                    String nodeLabel = node.labels().iterator().next();
                    GraphNode currentNode = new GraphNode(nodeLabel, nodeName);

                    if (prevNode != null) {
                        // 找到连接这两个节点的关系
                        for (org.neo4j.driver.types.Relationship rel : neo4jPath.relationships()) {
                            if (rel.startNodeId() == node.id() - 1 || rel.endNodeId() == node.id()) {
                                GraphRelation graphRel = new GraphRelation(
                                        prevNode, currentNode, rel.type(),
                                        new HashMap<>(rel.asMap()));
                                causalPath.addStep(currentNode, graphRel);
                                break;
                            }
                        }
                    }
                    prevNode = currentNode;
                }

                if (causalPath.getLength() > 0) {
                    paths.add(causalPath);
                }
            }
        }

        return paths;
    }

    @Override
    public boolean hasCausalLink(String fromName, String toName) throws Exception {
        try (Session session = driver.session()) {
            String cypher = "MATCH (a {name: $from})-[*1..5]->(b {name: $to}) RETURN count(*) > 0 as hasLink";
            Result result = session.run(cypher,
                    Values.parameters("from", fromName, "to", toName));

            if (result.hasNext()) {
                return result.next().get("hasLink").asBoolean();
            }
        }
        return false;
    }

    @Override
    public List<GraphNode> getPossibleEffects(String eventName) throws Exception {
        List<GraphNode> effects = new ArrayList<>();

        try (Session session = driver.session()) {
            String cypher = "MATCH (a {name: $name})-[:LEADS_TO|CAUSES|ENABLES]->(b) " +
                    "RETURN b, labels(b)[0] as label";

            Result result = session.run(cypher, Values.parameters("name", eventName));

            while (result.hasNext()) {
                Record record = result.next();
                effects.add(new GraphNode(
                        record.get("label").asString(),
                        record.get("b").get("name").asString()));
            }
        }

        return effects;
    }

    @Override
    public List<GraphNode> getPossibleCauses(String eventName) throws Exception {
        List<GraphNode> causes = new ArrayList<>();

        try (Session session = driver.session()) {
            String cypher = "MATCH (a)-[:LEADS_TO|CAUSES|ENABLES]->(b {name: $name}) " +
                    "RETURN a, labels(a)[0] as label";

            Result result = session.run(cypher, Values.parameters("name", eventName));

            while (result.hasNext()) {
                Record record = result.next();
                causes.add(new GraphNode(
                        record.get("label").asString(),
                        record.get("a").get("name").asString()));
            }
        }

        return causes;
    }

    @Override
    public double validateAction(String context, String action) throws Exception {
        // 检查上下文和动作之间的关系
        try (Session session = driver.session()) {
            // 1. 检查是否有直接的 ENABLES 或 INHIBITS 关系
            String cypher = "MATCH (ctx {name: $context})-[r]->(act {name: $action}) " +
                    "RETURN type(r) as relType, properties(r) as props";

            Result result = session.run(cypher,
                    Values.parameters("context", context, "action", action));

            double score = 0.0;

            while (result.hasNext()) {
                Record record = result.next();
                String relType = record.get("relType").asString();
                Map<String, Object> props = record.get("props").asMap();

                double weight = 1.0;
                if (props.containsKey("weight")) {
                    weight = ((Number) props.get("weight")).doubleValue();
                }

                if (GraphRelation.TYPE_ENABLES.equals(relType) ||
                        GraphRelation.TYPE_LEADS_TO.equals(relType)) {
                    score += weight;
                } else if (GraphRelation.TYPE_INHIBITS.equals(relType) ||
                        GraphRelation.TYPE_OPPOSES.equals(relType)) {
                    score -= weight;
                }
            }

            // 归一化到 [-1, 1]
            return Math.max(-1.0, Math.min(1.0, score));
        }
    }

    @Override
    public long getNodeCount() throws Exception {
        try (Session session = driver.session()) {
            Result result = session.run("MATCH (n) RETURN count(n) as count");
            if (result.hasNext()) {
                return result.next().get("count").asLong();
            }
        }
        return 0;
    }

    @Override
    public long getRelationCount() throws Exception {
        try (Session session = driver.session()) {
            Result result = session.run("MATCH ()-[r]->() RETURN count(r) as count");
            if (result.hasNext()) {
                return result.next().get("count").asLong();
            }
        }
        return 0;
    }

    @Override
    public void close() {
        if (driver != null) {
            driver.close();
            System.out.println(">>> [语义皮层] 连接已关闭");
        }
    }

    /**
     * 执行任意 Cypher 查询
     * 
     * @param cypher Cypher 查询语句
     * @param params 参数
     * @return 查询结果列表（每行是一个 Map）
     */
    public List<Map<String, Object>> executeCypher(String cypher, Map<String, Object> params) {
        List<Map<String, Object>> results = new ArrayList<>();
        try (Session session = driver.session()) {
            Result result = session.run(cypher, params != null ? params : new HashMap<>());
            while (result.hasNext()) {
                Record record = result.next();
                results.add(record.asMap());
            }
        } catch (Exception e) {
            System.err.println("Cypher 执行失败: " + e.getMessage());
        }
        return results;
    }
}
