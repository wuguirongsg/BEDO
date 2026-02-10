package org.bedo.memory;

import java.util.List;

/**
 * 向量存储接口 - 海马体的抽象
 * 
 * 定义向量数据库的基本操作：
 * - 存储经验快照
 * - 相似度搜索
 * - 更新和删除
 */
public interface VectorStore {

    /**
     * 初始化连接和集合
     */
    void initialize() throws Exception;

    /**
     * 存储新的记忆快照
     * 
     * @param snapshot 记忆快照
     */
    void store(MemorySnapshot snapshot) throws Exception;

    /**
     * 更新或插入记忆快照
     * 
     * @param contextKey 上下文键
     * @param vector     向量
     * @param strength   强度
     */
    void upsert(String contextKey, float[] vector, double strength) throws Exception;

    /**
     * 搜索最相似的记忆
     * 
     * @param queryVector 查询向量
     * @param threshold   相似度阈值 (0.0 ~ 1.0)
     * @param topK        返回数量
     * @return 匹配的记忆快照列表
     */
    List<MemorySnapshot> searchNearest(float[] queryVector, double threshold, int topK) throws Exception;

    /**
     * 根据上下文键获取记忆
     */
    MemorySnapshot getByContextKey(String contextKey) throws Exception;

    /**
     * 更新记忆强度
     */
    void updateStrength(String id, double newStrength) throws Exception;

    /**
     * 记录负反馈
     */
    void recordNegativeFeedback(String id) throws Exception;

    /**
     * 获取所有记忆（用于维护）
     */
    List<MemorySnapshot> getAll() throws Exception;

    /**
     * 删除记忆
     */
    void delete(String id) throws Exception;

    /**
     * 检查记忆是否存在
     */
    boolean exists(String contextKey) throws Exception;

    /**
     * 关闭连接
     */
    void close();

    /**
     * 获取向量维度
     */
    int getVectorDimension();
}
