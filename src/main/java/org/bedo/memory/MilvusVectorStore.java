package org.bedo.memory;

import io.milvus.client.MilvusClient;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.grpc.MutationResult;
import io.milvus.grpc.QueryResults;
import io.milvus.grpc.SearchResults;
import io.milvus.param.*;
import io.milvus.param.collection.*;
import io.milvus.param.dml.*;
import io.milvus.param.index.*;
import io.milvus.response.SearchResultsWrapper;

import java.util.*;

/**
 * Milvus 向量存储实现 - BEDO 的海马体
 * 
 * 使用 Milvus 向量数据库存储和检索经验记忆：
 * - 高效的向量相似度搜索
 * - 持久化存储
 * - 支持大规模数据
 */
public class MilvusVectorStore implements VectorStore {

    // Milvus 连接配置
    private final String host;
    private final int port;
    private final String collectionName;
    private final int vectorDimension;

    // Milvus 客户端
    private MilvusClient client;

    // 本地缓存（加速访问）
    private final Map<String, MemorySnapshot> localCache = new HashMap<>();

    // 字段名常量
    private static final String FIELD_ID = "id";
    private static final String FIELD_CONTEXT_KEY = "context_key";
    private static final String FIELD_CONTENT = "content"; // 新增内容字段
    private static final String FIELD_VECTOR = "vector";
    private static final String FIELD_STRENGTH = "strength";
    private static final String FIELD_POSITIVE_FEEDBACK = "positive_feedback";
    private static final String FIELD_NEGATIVE_FEEDBACK = "negative_feedback";
    private static final String FIELD_CREATED_AT = "created_at";
    private static final String FIELD_LAST_ACCESSED = "last_accessed";

    /**
     * 创建 Milvus 向量存储
     * 
     * @param host            Milvus 主机地址
     * @param port            Milvus 端口
     * @param collectionName  集合名称
     * @param vectorDimension 向量维度
     */
    public MilvusVectorStore(String host, int port, String collectionName, int vectorDimension) {
        this.host = host;
        this.port = port;
        this.collectionName = collectionName;
        this.vectorDimension = vectorDimension;
    }

    /**
     * 使用默认配置创建
     */
    public MilvusVectorStore(int vectorDimension) {
        // 升级集合名称以强制重建 Schema (v2)
        this("localhost", 19530, "bedo_memory_v2", vectorDimension);
    }

    @Override
    public void initialize() throws Exception {
        System.out.println(">>> [海马体] 连接 Milvus: " + host + ":" + port);

        // 创建连接
        ConnectParam connectParam = ConnectParam.newBuilder()
                .withHost(host)
                .withPort(port)
                .build();

        client = new MilvusServiceClient(connectParam);

        // 检查集合是否存在
        R<Boolean> hasCollection = client.hasCollection(
                HasCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .build());

        if (hasCollection.getData() == null || !hasCollection.getData()) {
            createCollection();
        } else {
            System.out.println(">>> [海马体] 集合已存在: " + collectionName);
        }

        // 加载集合到内存
        client.loadCollection(
                LoadCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .build());

        System.out.println(">>> [海马体] 初始化完成，向量维度: " + vectorDimension);
    }

    /**
     * 创建 Milvus 集合
     */
    private void createCollection() throws Exception {
        System.out.println(">>> [海马体] 创建集合: " + collectionName);

        // 定义字段
        FieldType idField = FieldType.newBuilder()
                .withName(FIELD_ID)
                .withDataType(DataType.VarChar)
                .withMaxLength(64)
                .withPrimaryKey(true)
                .build();

        FieldType contextKeyField = FieldType.newBuilder()
                .withName(FIELD_CONTEXT_KEY)
                .withDataType(DataType.VarChar)
                .withMaxLength(256)
                .build();

        // 新增：完整内容字段
        FieldType contentField = FieldType.newBuilder()
                .withName(FIELD_CONTENT)
                .withDataType(DataType.VarChar)
                .withMaxLength(8192) // 支持长文本
                .build();

        FieldType vectorField = FieldType.newBuilder()
                .withName(FIELD_VECTOR)
                .withDataType(DataType.FloatVector)
                .withDimension(vectorDimension)
                .build();

        FieldType strengthField = FieldType.newBuilder()
                .withName(FIELD_STRENGTH)
                .withDataType(DataType.Double)
                .build();

        FieldType positiveFeedbackField = FieldType.newBuilder()
                .withName(FIELD_POSITIVE_FEEDBACK)
                .withDataType(DataType.Int32)
                .build();

        FieldType negativeFeedbackField = FieldType.newBuilder()
                .withName(FIELD_NEGATIVE_FEEDBACK)
                .withDataType(DataType.Int32)
                .build();

        FieldType createdAtField = FieldType.newBuilder()
                .withName(FIELD_CREATED_AT)
                .withDataType(DataType.Int64)
                .build();

        FieldType lastAccessedField = FieldType.newBuilder()
                .withName(FIELD_LAST_ACCESSED)
                .withDataType(DataType.Int64)
                .build();

        // 创建集合
        CreateCollectionParam createParam = CreateCollectionParam.newBuilder()
                .withCollectionName(collectionName)
                .withDescription("BEDO Memory Storage - Hippocampus V2")
                .addFieldType(idField)
                .addFieldType(contextKeyField)
                .addFieldType(contentField) // 添加内容字段
                .addFieldType(vectorField)
                .addFieldType(strengthField)
                .addFieldType(positiveFeedbackField)
                .addFieldType(negativeFeedbackField)
                .addFieldType(createdAtField)
                .addFieldType(lastAccessedField)
                .build();

        R<RpcStatus> response = client.createCollection(createParam);
        if (response.getStatus() != R.Status.Success.getCode()) {
            throw new Exception("创建集合失败: " + response.getMessage());
        }

        // 创建向量索引
        CreateIndexParam indexParam = CreateIndexParam.newBuilder()
                .withCollectionName(collectionName)
                .withFieldName(FIELD_VECTOR)
                .withIndexType(IndexType.IVF_FLAT)
                .withMetricType(MetricType.COSINE)
                .withExtraParam("{\"nlist\": 128}")
                .build();

        R<RpcStatus> indexResponse = client.createIndex(indexParam);
        if (indexResponse.getStatus() != R.Status.Success.getCode()) {
            throw new Exception("创建索引失败: " + indexResponse.getMessage());
        }

        System.out.println(">>> [海马体] 集合和索引创建成功");
    }

    @Override
    public void store(MemorySnapshot snapshot) throws Exception {
        List<String> ids = Collections.singletonList(snapshot.getId());
        List<String> contextKeys = Collections.singletonList(snapshot.getContextKey());

        // 确保 content 不为空
        String content = snapshot.getContent();
        if (content == null)
            content = snapshot.getContextKey();
        List<String> contents = Collections.singletonList(content);

        List<List<Float>> vectors = Collections.singletonList(toFloatList(snapshot.getVector()));
        List<Double> strengths = Collections.singletonList(snapshot.getStrength());
        List<Integer> positiveFeedbacks = Collections.singletonList(snapshot.getPositiveFeedbackCount());
        List<Integer> negativeFeedbacks = Collections.singletonList(snapshot.getNegativeFeedbackCount());
        List<Long> createdAts = Collections.singletonList(snapshot.getCreatedAt());
        List<Long> lastAccessedAts = Collections.singletonList(snapshot.getLastAccessedAt());

        List<InsertParam.Field> fields = Arrays.asList(
                new InsertParam.Field(FIELD_ID, ids),
                new InsertParam.Field(FIELD_CONTEXT_KEY, contextKeys),
                new InsertParam.Field(FIELD_CONTENT, contents), // 插入内容
                new InsertParam.Field(FIELD_VECTOR, vectors),
                new InsertParam.Field(FIELD_STRENGTH, strengths),
                new InsertParam.Field(FIELD_POSITIVE_FEEDBACK, positiveFeedbacks),
                new InsertParam.Field(FIELD_NEGATIVE_FEEDBACK, negativeFeedbacks),
                new InsertParam.Field(FIELD_CREATED_AT, createdAts),
                new InsertParam.Field(FIELD_LAST_ACCESSED, lastAccessedAts));

        InsertParam insertParam = InsertParam.newBuilder()
                .withCollectionName(collectionName)
                .withFields(fields)
                .build();

        R<MutationResult> response = client.insert(insertParam);
        if (response.getStatus() != R.Status.Success.getCode()) {
            throw new Exception("存储记忆失败: " + response.getMessage());
        }

        // 更新本地缓存
        localCache.put(snapshot.getContextKey(), snapshot);

        System.out.println(">>> [海马体] 存储记忆: " + snapshot.getContextKey());
        System.out.println(">>> [海马体] 内容预览: " + (content.length() > 50 ? content.substring(0, 50) + "..." : content));
    }

    @Override
    public void upsert(String contextKey, float[] vector, double strength) throws Exception {
        // 先检查是否存在
        MemorySnapshot existing = getByContextKey(contextKey);

        if (existing != null) {
            // 更新现有记忆
            existing.setVector(vector);
            existing.reinforce(strength * 0.1); // 增强记忆
            delete(existing.getId());
            store(existing);
        } else {
            // 创建新记忆
            MemorySnapshot snapshot = new MemorySnapshot(contextKey, vector, strength);
            store(snapshot);
        }
    }

    @Override
    public List<MemorySnapshot> searchNearest(float[] queryVector, double threshold, int topK) throws Exception {
        List<List<Float>> vectors = Collections.singletonList(toFloatList(queryVector));

        SearchParam searchParam = SearchParam.newBuilder()
                .withCollectionName(collectionName)
                .withMetricType(MetricType.COSINE)
                .withOutFields(Arrays.asList(
                        FIELD_ID, FIELD_CONTEXT_KEY, FIELD_CONTENT, FIELD_STRENGTH, // 查询内容字段
                        FIELD_POSITIVE_FEEDBACK, FIELD_NEGATIVE_FEEDBACK,
                        FIELD_CREATED_AT, FIELD_LAST_ACCESSED))
                .withTopK(topK)
                .withVectors(vectors)
                .withVectorFieldName(FIELD_VECTOR)
                .withParams("{\"nprobe\": 10}")
                .build();

        R<SearchResults> response = client.search(searchParam);
        if (response.getStatus() != R.Status.Success.getCode()) {
            throw new Exception("搜索失败: " + response.getMessage());
        }

        List<MemorySnapshot> results = new ArrayList<>();
        SearchResultsWrapper wrapper = new SearchResultsWrapper(response.getData().getResults());

        if (wrapper.getRowRecords(0) != null) {
            for (int i = 0; i < wrapper.getRowRecords(0).size(); i++) {
                float score = (Float) wrapper.getIDScore(0).get(i).getScore();

                // 余弦相似度过滤
                if (score >= threshold) {
                    SearchResultsWrapper.IDScore idScore = wrapper.getIDScore(0).get(i);
                    Map<String, Object> row = wrapper.getRowRecords(0).get(i).getFieldValues();

                    String id = (String) row.get(FIELD_ID);
                    String key = (String) row.get(FIELD_CONTEXT_KEY);
                    String content = (String) row.get(FIELD_CONTENT); // 获取内容

                    // 兼容旧数据
                    if (content == null)
                        content = key;

                    double strength = (Double) row.get(FIELD_STRENGTH);
                    int posFeedback = (Integer) row.get(FIELD_POSITIVE_FEEDBACK);
                    int negFeedback = (Integer) row.get(FIELD_NEGATIVE_FEEDBACK);
                    long createdAt = (Long) row.get(FIELD_CREATED_AT);
                    long lastAccessed = (Long) row.get(FIELD_LAST_ACCESSED);

                    MemorySnapshot snapshot = new MemorySnapshot(
                            id, key, content, queryVector, // 注意：queryVector 仅作占位
                            null, strength, createdAt, lastAccessed,
                            posFeedback, negFeedback);
                    results.add(snapshot);
                }
            }
        }

        return results;
    }

    @Override
    public MemorySnapshot getByContextKey(String contextKey) throws Exception {
        // 先查本地缓存
        if (localCache.containsKey(contextKey)) {
            return localCache.get(contextKey);
        }

        // 查询 Milvus
        String expr = FIELD_CONTEXT_KEY + " == \"" + contextKey + "\"";
        QueryParam queryParam = QueryParam.newBuilder()
                .withCollectionName(collectionName)
                .withExpr(expr)
                .withOutFields(Arrays.asList(
                        FIELD_ID, FIELD_CONTEXT_KEY, FIELD_STRENGTH,
                        FIELD_POSITIVE_FEEDBACK, FIELD_NEGATIVE_FEEDBACK,
                        FIELD_CREATED_AT, FIELD_LAST_ACCESSED))
                .build();

        R<QueryResults> response = client.query(queryParam);
        if (response.getStatus() != R.Status.Success.getCode()) {
            return null;
        }

        // 解析结果（简化处理）
        // 实际使用中需要更完整的解析逻辑
        return null;
    }

    @Override
    public void updateStrength(String id, double newStrength) throws Exception {
        // Milvus 不支持直接更新，需要删除后重新插入
        // 这里简化处理，实际应用中需要更复杂的逻辑
        MemorySnapshot snapshot = localCache.values().stream()
                .filter(s -> s.getId().equals(id))
                .findFirst()
                .orElse(null);

        if (snapshot != null) {
            snapshot.setStrength(newStrength);
        }
    }

    @Override
    public void recordNegativeFeedback(String id) throws Exception {
        MemorySnapshot snapshot = localCache.values().stream()
                .filter(s -> s.getId().equals(id))
                .findFirst()
                .orElse(null);

        if (snapshot != null) {
            snapshot.recordNegativeFeedback();
        }
    }

    @Override
    public List<MemorySnapshot> getAll() throws Exception {
        return new ArrayList<>(localCache.values());
    }

    @Override
    public void delete(String id) throws Exception {
        String expr = FIELD_ID + " in [\"" + id + "\"]";
        DeleteParam deleteParam = DeleteParam.newBuilder()
                .withCollectionName(collectionName)
                .withExpr(expr)
                .build();

        client.delete(deleteParam);

        // 从缓存中删除
        localCache.values().removeIf(s -> s.getId().equals(id));
    }

    @Override
    public boolean exists(String contextKey) throws Exception {
        return getByContextKey(contextKey) != null || localCache.containsKey(contextKey);
    }

    @Override
    public void close() {
        if (client != null) {
            client.close();
            System.out.println(">>> [海马体] 连接已关闭");
        }
    }

    @Override
    public int getVectorDimension() {
        return vectorDimension;
    }

    /**
     * 将 float[] 转换为 List<Float>
     */
    private List<Float> toFloatList(float[] array) {
        List<Float> list = new ArrayList<>(array.length);
        for (float f : array) {
            list.add(f);
        }
        return list;
    }
}
