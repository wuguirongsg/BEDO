package org.bedo.memory;

import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * 短期对话缓存 - 工作记忆
 * 
 * 特性：
 * - LRU 策略：最多保留 maxSize 条消息
 * - TTL 过期：超过 ttlMs 毫秒的消息自动清理
 * - 线程安全：支持并发访问
 * 
 * 类似人类的工作记忆，保持最近的对话上下文，
 * 用于 LLM 调用时提供对话历史。
 */
public class ConversationCache {

    /**
     * 对话消息
     */
    public static class Message {
        private final String role; // "user" 或 "assistant"
        private final String content; // 消息内容
        private final long timestamp; // 创建时间戳
        private double importance; // 重要性分数 (奖励时增加)

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
            this.timestamp = System.currentTimeMillis();
            this.importance = 1.0;
        }

        public String getRole() {
            return role;
        }

        public String getContent() {
            return content;
        }

        public long getTimestamp() {
            return timestamp;
        }

        public double getImportance() {
            return importance;
        }

        public void boost(double amount) {
            this.importance += amount;
        }

        public boolean isExpired(long ttlMs) {
            return System.currentTimeMillis() - timestamp > ttlMs;
        }

        @Override
        public String toString() {
            return String.format("[%s]: %s", role,
                    content.length() > 50 ? content.substring(0, 50) + "..." : content);
        }
    }

    // 配置
    private final int maxSize;
    private final long ttlMs;

    // 消息存储 (双端队列，最新在尾部)
    private final Deque<Message> messages;

    // 最近一次用户输入和助手回复（用于奖惩时获取）
    private Message lastUserMessage;
    private Message lastAssistantMessage;

    /**
     * 创建对话缓存
     * 
     * @param maxSize 最大消息数量
     * @param ttlMs   消息过期时间（毫秒）
     */
    public ConversationCache(int maxSize, long ttlMs) {
        this.maxSize = maxSize;
        this.ttlMs = ttlMs;
        this.messages = new ConcurrentLinkedDeque<>();
    }

    /**
     * 使用默认配置创建（100条，1小时）
     */
    public ConversationCache() {
        this(100, 3600_000);
    }

    /**
     * 添加用户消息
     */
    public void addUserMessage(String content) {
        Message msg = new Message("user", content);
        addMessage(msg);
        lastUserMessage = msg;
    }

    /**
     * 添加助手回复
     */
    public void addAssistantMessage(String content) {
        Message msg = new Message("assistant", content);
        addMessage(msg);
        lastAssistantMessage = msg;
    }

    /**
     * 添加消息（内部方法）
     */
    private void addMessage(Message msg) {
        // 先清理过期消息
        cleanup();

        // 如果超过容量限制，移除最旧的
        while (messages.size() >= maxSize) {
            messages.pollFirst();
        }

        messages.addLast(msg);
    }

    /**
     * 获取最近 N 条对话作为上下文
     * 
     * @param n 消息数量
     * @return 按时间顺序的消息列表
     */
    public List<Message> getRecentContext(int n) {
        cleanup();

        List<Message> result = new ArrayList<>();
        Iterator<Message> it = messages.descendingIterator();

        while (it.hasNext() && result.size() < n) {
            result.add(0, it.next()); // 插入到开头保持顺序
        }

        return result;
    }

    /**
     * 获取所有未过期的消息
     */
    public List<Message> getAllMessages() {
        cleanup();
        return new ArrayList<>(messages);
    }

    /**
     * 获取格式化的对话历史（用于 LLM）
     */
    public String getFormattedHistory(int n) {
        List<Message> context = getRecentContext(n);
        StringBuilder sb = new StringBuilder();

        for (Message msg : context) {
            sb.append(msg.getRole().equals("user") ? "用户: " : "BEDO: ");
            sb.append(msg.getContent());
            sb.append("\n");
        }

        return sb.toString();
    }

    /**
     * 获取最近的用户-助手对话对
     */
    public String getLastExchange() {
        if (lastUserMessage == null || lastAssistantMessage == null) {
            return null;
        }
        return "用户: " + lastUserMessage.getContent() +
                "\nBEDO: " + lastAssistantMessage.getContent();
    }

    /**
     * 获取最近的用户消息
     */
    public Message getLastUserMessage() {
        return lastUserMessage;
    }

    /**
     * 获取最近的助手消息
     */
    public Message getLastAssistantMessage() {
        return lastAssistantMessage;
    }

    /**
     * 提升最近对话的重要性（奖励时调用）
     */
    public void boostLastExchange(double amount) {
        if (lastUserMessage != null) {
            lastUserMessage.boost(amount);
        }
        if (lastAssistantMessage != null) {
            lastAssistantMessage.boost(amount);
        }
    }

    /**
     * 清理过期消息
     */
    public void cleanup() {
        messages.removeIf(m -> m.isExpired(ttlMs));
    }

    /**
     * 获取缓存大小
     */
    public int size() {
        return messages.size();
    }

    /**
     * 清空缓存
     */
    public void clear() {
        messages.clear();
        lastUserMessage = null;
        lastAssistantMessage = null;
    }

    /**
     * 获取统计信息
     */
    public String getStats() {
        cleanup();
        double avgImportance = messages.stream()
                .mapToDouble(Message::getImportance)
                .average().orElse(0);

        return String.format("对话缓存: %d/%d 条, 平均重要性: %.2f",
                messages.size(), maxSize, avgImportance);
    }
}
