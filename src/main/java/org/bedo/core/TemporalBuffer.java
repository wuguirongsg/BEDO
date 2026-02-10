package org.bedo.core;

import java.util.*;

/**
 * 时序缓冲区 - 记录事件的时间序列
 * 
 * 模拟大脑的短期记忆和工作记忆：
 * - 记住最近发生的事件序列
 * - 追踪事件之间的时间关系
 * - 为因果学习提供时间上下文
 * 
 * 关键功能：
 * 1. 事件记录：什么事件在什么时间发生
 * 2. 因果链追踪：A事件后多久发生了B事件
 * 3. 模式检测：识别重复出现的序列
 */
public class TemporalBuffer {

    // 事件历史记录
    private final LinkedList<TemporalEvent> eventHistory = new LinkedList<>();

    // 最大历史长度
    private final int maxHistorySize;

    // 当前时钟
    private long currentTick = 0;

    // 活跃的因果链（等待结果验证）
    private final List<CausalChain> activeCausalChains = new ArrayList<>();

    /**
     * 创建时序缓冲区
     * 
     * @param maxHistorySize 最大历史记录数量
     */
    public TemporalBuffer(int maxHistorySize) {
        this.maxHistorySize = maxHistorySize;
    }

    /**
     * 使用默认配置创建
     */
    public TemporalBuffer() {
        this(1000);
    }

    /**
     * 记录一个事件
     * 
     * @param eventType     事件类型
     * @param activeNeurons 该事件激活的神经元集合
     */
    public void recordEvent(String eventType, Set<Integer> activeNeurons) {
        TemporalEvent event = new TemporalEvent(currentTick, eventType, activeNeurons);
        eventHistory.addLast(event);

        // 维护历史长度
        while (eventHistory.size() > maxHistorySize) {
            eventHistory.removeFirst();
        }

        // 更新活跃的因果链
        updateCausalChains(event);
    }

    /**
     * 记录一个简单事件（只有类型，没有神经元信息）
     */
    public void recordEvent(String eventType) {
        recordEvent(eventType, new HashSet<>());
    }

    /**
     * 推进时钟
     */
    public void tick() {
        currentTick++;

        // 清理过期的因果链
        cleanupExpiredChains();
    }

    /**
     * 推进多个tick
     */
    public void tick(int count) {
        for (int i = 0; i < count; i++) {
            tick();
        }
    }

    /**
     * 开始一个新的因果链（当检测到可能的原因事件时）
     * 
     * @param causeEvent   原因事件
     * @param timeoutTicks 超时时间（多久后如果没有结果就放弃）
     */
    public CausalChain startCausalChain(TemporalEvent causeEvent, int timeoutTicks) {
        CausalChain chain = new CausalChain(causeEvent, currentTick + timeoutTicks);
        activeCausalChains.add(chain);
        return chain;
    }

    /**
     * 完成一个因果链（当结果事件发生时）
     * 
     * @param effectEventType 结果事件类型
     * @param reward          奖励值（正=好结果，负=坏结果）
     * @return 匹配到的因果链列表
     */
    public List<CausalChain> completeCausalChains(String effectEventType, double reward) {
        List<CausalChain> completed = new ArrayList<>();

        Iterator<CausalChain> it = activeCausalChains.iterator();
        while (it.hasNext()) {
            CausalChain chain = it.next();
            if (!chain.isExpired(currentTick)) {
                chain.complete(effectEventType, reward, currentTick);
                completed.add(chain);
                it.remove();
            }
        }

        return completed;
    }

    /**
     * 获取最近N个事件
     */
    public List<TemporalEvent> getRecentEvents(int count) {
        int size = Math.min(count, eventHistory.size());
        List<TemporalEvent> recent = new ArrayList<>();

        Iterator<TemporalEvent> it = eventHistory.descendingIterator();
        for (int i = 0; i < size && it.hasNext(); i++) {
            recent.add(it.next());
        }

        Collections.reverse(recent);
        return recent;
    }

    /**
     * 查找特定类型的历史事件
     */
    public List<TemporalEvent> findEvents(String eventType) {
        List<TemporalEvent> found = new ArrayList<>();
        for (TemporalEvent event : eventHistory) {
            if (event.getEventType().equals(eventType)) {
                found.add(event);
            }
        }
        return found;
    }

    /**
     * 计算两种事件的共现频率
     * 
     * @param eventTypeA 事件A类型
     * @param eventTypeB 事件B类型
     * @param maxDelay   A和B之间的最大时间间隔
     */
    public double calculateCooccurrence(String eventTypeA, String eventTypeB, int maxDelay) {
        int cooccurrences = 0;
        int totalA = 0;

        for (int i = 0; i < eventHistory.size(); i++) {
            TemporalEvent eventA = eventHistory.get(i);
            if (eventA.getEventType().equals(eventTypeA)) {
                totalA++;

                // 检查后续是否有事件B
                for (int j = i + 1; j < eventHistory.size(); j++) {
                    TemporalEvent eventB = eventHistory.get(j);
                    long delay = eventB.getTimestamp() - eventA.getTimestamp();

                    if (delay > maxDelay)
                        break;

                    if (eventB.getEventType().equals(eventTypeB)) {
                        cooccurrences++;
                        break;
                    }
                }
            }
        }

        return totalA > 0 ? (double) cooccurrences / totalA : 0.0;
    }

    private void updateCausalChains(TemporalEvent newEvent) {
        // 可以在这里添加自动因果链检测逻辑
    }

    private void cleanupExpiredChains() {
        activeCausalChains.removeIf(chain -> chain.isExpired(currentTick));
    }

    // ============ Getters ============

    public long getCurrentTick() {
        return currentTick;
    }

    public int getHistorySize() {
        return eventHistory.size();
    }

    public List<CausalChain> getActiveCausalChains() {
        return activeCausalChains;
    }

    /**
     * 时序事件
     */
    public static class TemporalEvent {
        private final long timestamp;
        private final String eventType;
        private final Set<Integer> activeNeurons;

        public TemporalEvent(long timestamp, String eventType, Set<Integer> activeNeurons) {
            this.timestamp = timestamp;
            this.eventType = eventType;
            this.activeNeurons = new HashSet<>(activeNeurons);
        }

        public long getTimestamp() {
            return timestamp;
        }

        public String getEventType() {
            return eventType;
        }

        public Set<Integer> getActiveNeurons() {
            return activeNeurons;
        }

        @Override
        public String toString() {
            return String.format("Event[t=%d, type=%s, neurons=%d]",
                    timestamp, eventType, activeNeurons.size());
        }
    }

    /**
     * 因果链 - 记录原因事件到结果事件的关联
     */
    public static class CausalChain {
        private final TemporalEvent causeEvent;
        private final long expirationTick;

        private String effectEventType;
        private double reward;
        private long effectTick;
        private boolean completed = false;

        public CausalChain(TemporalEvent causeEvent, long expirationTick) {
            this.causeEvent = causeEvent;
            this.expirationTick = expirationTick;
        }

        public void complete(String effectEventType, double reward, long effectTick) {
            this.effectEventType = effectEventType;
            this.reward = reward;
            this.effectTick = effectTick;
            this.completed = true;
        }

        public boolean isExpired(long currentTick) {
            return !completed && currentTick > expirationTick;
        }

        public long getDelay() {
            return completed ? effectTick - causeEvent.getTimestamp() : -1;
        }

        // Getters
        public TemporalEvent getCauseEvent() {
            return causeEvent;
        }

        public String getEffectEventType() {
            return effectEventType;
        }

        public double getReward() {
            return reward;
        }

        public boolean isCompleted() {
            return completed;
        }

        @Override
        public String toString() {
            if (completed) {
                return String.format("CausalChain[%s -> %s, delay=%d, reward=%.1f]",
                        causeEvent.getEventType(), effectEventType, getDelay(), reward);
            } else {
                return String.format("CausalChain[%s -> ?, pending]", causeEvent.getEventType());
            }
        }
    }
}
