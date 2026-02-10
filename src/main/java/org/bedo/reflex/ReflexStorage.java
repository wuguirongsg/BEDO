package org.bedo.reflex;

import org.bedo.graph.GraphRelation;
import org.bedo.graph.Neo4jKnowledgeGraph;
import org.bedo.memory.MilvusVectorStore;
import org.bedo.memory.MemorySnapshot;

import java.util.*;

/**
 * 反射存储 - Neo4j + Milvus 混合存储
 * 
 * 存储分工：
 * - Milvus：输入模式向量（支持语义相似度匹配）
 * - Neo4j：反射弧结构（Pattern → Output 连接及权重）
 * 
 * 查询流程：
 * 1. 输入文本 → Milvus 向量搜索 → 找到相似模式
 * 2. 模式ID → Neo4j 图查询 → 找到反射弧及权重
 * 3. 返回最强输出
 */
public class ReflexStorage {

    // 存储后端
    private Neo4jKnowledgeGraph neo4j;
    private MilvusVectorStore milvus;

    // 是否已初始化
    private boolean neo4jInitialized = false;
    private boolean milvusInitialized = false;

    // 节点标签
    private static final String PATTERN_LABEL = "ReflexPattern";
    private static final String OUTPUT_LABEL = "ReflexOutput";
    private static final String REFLEX_RELATION = "REFLEX";

    /**
     * 创建反射存储（仅 Neo4j）
     */
    public ReflexStorage(Neo4jKnowledgeGraph neo4j) {
        this.neo4j = neo4j;
    }

    /**
     * 创建反射存储（Neo4j + Milvus）
     */
    public ReflexStorage(Neo4jKnowledgeGraph neo4j, MilvusVectorStore milvus) {
        this.neo4j = neo4j;
        this.milvus = milvus;
    }

    /**
     * 初始化存储
     */
    public void initialize() {
        if (neo4j != null && !neo4jInitialized) {
            try {
                neo4j.initialize();
                neo4jInitialized = true;
                System.out.println(">>> [反射存储] Neo4j 初始化完成");
            } catch (Exception e) {
                System.err.println(">>> [反射存储] Neo4j 初始化失败: " + e.getMessage());
            }
        }

        if (milvus != null && !milvusInitialized) {
            try {
                milvus.initialize();
                milvusInitialized = true;
                System.out.println(">>> [反射存储] Milvus 初始化完成");
            } catch (Exception e) {
                System.err.println(">>> [反射存储] Milvus 初始化失败: " + e.getMessage());
            }
        }
    }

    /**
     * 保存反射弧到 Neo4j
     * 
     * @param patternId   模式ID
     * @param patternText 原始输入文本
     * @param outputLabel 输出标签
     * @param weight      突触权重
     */
    public void saveReflex(String patternId, String patternText, String outputLabel, double weight) {
        if (neo4j == null || !neo4jInitialized) {
            System.out.println(">>> [反射存储] Neo4j 未配置，跳过保存");
            return;
        }

        try {
            // 1. 创建/更新模式节点
            Map<String, Object> patternProps = new HashMap<>();
            patternProps.put("text", patternText);
            patternProps.put("updated_at", System.currentTimeMillis());
            neo4j.upsertNode(PATTERN_LABEL, patternId, patternProps);

            // 2. 创建/更新输出节点
            Map<String, Object> outputProps = new HashMap<>();
            outputProps.put("updated_at", System.currentTimeMillis());
            neo4j.upsertNode(OUTPUT_LABEL, outputLabel, outputProps);

            // 3. 创建/更新反射弧关系
            Map<String, Object> reflexProps = new HashMap<>();
            reflexProps.put("weight", weight);
            reflexProps.put("updated_at", System.currentTimeMillis());
            neo4j.createRelation(PATTERN_LABEL, patternId, OUTPUT_LABEL, outputLabel, REFLEX_RELATION, reflexProps);

            System.out.printf(">>> [反射存储] 保存反射弧: %s -> %s (权重=%.3f)%n", patternId, outputLabel, weight);
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 保存失败: " + e.getMessage());
        }
    }

    /**
     * 保存输入向量到 Milvus（用于语义匹配）
     * 
     * @param patternId   模式ID
     * @param patternText 原始输入文本
     * @param vector      输入向量
     */
    public void savePatternVector(String patternId, String patternText, float[] vector) {
        if (milvus == null || !milvusInitialized) {
            System.out.println(">>> [反射存储] Milvus 未配置，跳过向量保存");
            return;
        }

        try {
            MemorySnapshot snapshot = new MemorySnapshot(patternId, vector, 1.0);
            milvus.store(snapshot);
            System.out.printf(">>> [反射存储] 保存模式向量: %s%n", patternId);
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 向量保存失败: " + e.getMessage());
        }
    }

    /**
     * 通过向量相似度查找匹配的模式
     * 
     * @param queryVector 查询向量
     * @param threshold   相似度阈值
     * @param topK        返回数量
     * @return 匹配的模式ID列表
     */
    public List<String> findSimilarPatterns(float[] queryVector, double threshold, int topK) {
        List<String> results = new ArrayList<>();

        if (milvus == null || !milvusInitialized) {
            return results;
        }

        try {
            List<MemorySnapshot> matches = milvus.searchNearest(queryVector, threshold, topK);
            for (MemorySnapshot match : matches) {
                results.add(match.getContextKey());
            }
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 向量搜索失败: " + e.getMessage());
        }

        return results;
    }

    /**
     * 从 Neo4j 查找模式对应的反射输出
     * 
     * @param patternId 模式ID
     * @return 输出标签 -> 权重 的映射
     */
    public Map<String, Double> getReflexOutputs(String patternId) {
        Map<String, Double> outputs = new HashMap<>();

        if (neo4j == null || !neo4jInitialized) {
            return outputs;
        }

        try {
            // 查询从该模式出发的所有反射弧
            List<GraphRelation> relations = neo4j.getOutgoingRelations(PATTERN_LABEL, patternId);

            for (GraphRelation rel : relations) {
                if (REFLEX_RELATION.equals(rel.getType())) {
                    String targetName = rel.getTarget().getName();
                    Map<String, Object> props = rel.getProperties();
                    Double weight = 0.5;
                    if (props != null && props.get("weight") != null) {
                        weight = ((Number) props.get("weight")).doubleValue();
                    }
                    outputs.put(targetName, weight);
                }
            }
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 查询失败: " + e.getMessage());
        }

        return outputs;
    }

    /**
     * 更新反射弧权重
     * 
     * @param patternId   模式ID
     * @param outputLabel 输出标签
     * @param newWeight   新权重
     */
    public void updateWeight(String patternId, String outputLabel, double newWeight) {
        if (neo4j == null || !neo4jInitialized)
            return;

        try {
            Map<String, Object> props = new HashMap<>();
            props.put("weight", newWeight);
            props.put("updated_at", System.currentTimeMillis());

            neo4j.createRelation(PATTERN_LABEL, patternId, OUTPUT_LABEL, outputLabel, REFLEX_RELATION, props);
            System.out.printf(">>> [反射存储] 更新权重: %s -> %s = %.3f%n", patternId, outputLabel, newWeight);
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 更新权重失败: " + e.getMessage());
        }
    }

    /**
     * 加载所有反射弧到内存
     * 
     * @return 模式ID -> (输出 -> 权重) 的映射
     */
    public Map<String, Map<String, Double>> loadAllReflexes() {
        Map<String, Map<String, Double>> allReflexes = new HashMap<>();

        if (neo4j == null || !neo4jInitialized) {
            return allReflexes;
        }

        try {
            // 查询所有反射: Pattern -[REFLEX]-> Output
            // 返回: 模式文本, 输出标签, 权重
            String cypher = "MATCH (p:ReflexPattern)-[r:REFLEX]->(o:ReflexOutput) " +
                    "RETURN p.text AS text, o.name AS output, r.weight AS weight";

            List<Map<String, Object>> results = neo4j.executeCypher(cypher, null);

            int count = 0;
            for (Map<String, Object> row : results) {
                String text = (String) row.get("text");
                String output = (String) row.get("output");
                double weight = 0.5;
                Object weightObj = row.get("weight");
                if (weightObj instanceof Number) {
                    weight = ((Number) weightObj).doubleValue();
                }

                allReflexes.computeIfAbsent(text, k -> new HashMap<>()).put(output, weight);
                count++;
            }

            System.out.printf(">>> [反射存储] 加载了 %d 条反射规则%n", count);
        } catch (Exception e) {
            System.err.println(">>> [反射存储] 加载失败: " + e.getMessage());
        }

        return allReflexes;
    }

    /**
     * 获取统计信息
     */
    public String getStats() {
        long patternCount = 0;

        if (neo4j != null && neo4jInitialized) {
            try {
                patternCount = neo4j.getNodeCount();
            } catch (Exception e) {
                // 忽略错误
            }
        }

        return String.format("ReflexStorage[neo4j=%b, milvus=%b, patterns~%d]",
                neo4jInitialized, milvusInitialized, patternCount);
    }

    /**
     * 关闭连接
     */
    public void close() {
        if (neo4j != null) {
            neo4j.close();
        }
        if (milvus != null) {
            milvus.close();
        }
    }

    // ============ Getters ============

    public boolean isNeo4jInitialized() {
        return neo4jInitialized;
    }

    public boolean isMilvusInitialized() {
        return milvusInitialized;
    }

    @Override
    public String toString() {
        return getStats();
    }
}
