package org.bedo.core;

import java.util.*;

/**
 * 序列记忆 - 记录和回放脉冲序列
 * 
 * 模拟大脑的程序性记忆：
 * - 记录执行动作的脉冲序列
 * - 支持序列回放
 * - 计算输出与记录的匹配度
 * 
 * 关键概念：
 * - SpikeFrame: 一帧（一个tick）中激活的神经元集合
 * - Sequence: 多帧组成的完整序列
 */
public class SequenceMemory {

    /**
     * 一帧脉冲数据
     */
    public static class SpikeFrame {
        private final long tick;
        private final Set<Integer> activeNeurons;

        public SpikeFrame(long tick, Set<Integer> activeNeurons) {
            this.tick = tick;
            this.activeNeurons = new HashSet<>(activeNeurons);
        }

        public long getTick() {
            return tick;
        }

        public Set<Integer> getActiveNeurons() {
            return activeNeurons;
        }

        public boolean isEmpty() {
            return activeNeurons.isEmpty();
        }

        /**
         * 计算与另一帧的相似度 (Jaccard 系数)
         */
        public double similarityTo(SpikeFrame other) {
            if (this.isEmpty() && other.isEmpty()) {
                return 1.0; // 两个都是空的，完全匹配
            }
            if (this.isEmpty() || other.isEmpty()) {
                return 0.0; // 一个空一个不空，完全不匹配
            }

            Set<Integer> intersection = new HashSet<>(this.activeNeurons);
            intersection.retainAll(other.activeNeurons);

            Set<Integer> union = new HashSet<>(this.activeNeurons);
            union.addAll(other.activeNeurons);

            return (double) intersection.size() / union.size();
        }

        @Override
        public String toString() {
            return String.format("Frame[t=%d, neurons=%s]", tick, activeNeurons);
        }
    }

    // 记录的序列
    private final List<SpikeFrame> recordedFrames = new ArrayList<>();

    // 回放索引
    private int replayIndex = 0;

    // 是否正在记录
    private boolean recording = false;

    // 记录开始的 tick
    private long recordStartTick = 0;

    /**
     * 开始记录新序列
     */
    public void startRecording(long currentTick) {
        recordedFrames.clear();
        replayIndex = 0;
        recording = true;
        recordStartTick = currentTick;
        System.out.println(">>> 开始记录序列 @tick=" + currentTick);
    }

    /**
     * 停止记录
     */
    public void stopRecording() {
        recording = false;
        System.out.println(">>> 停止记录，共 " + recordedFrames.size() + " 帧");
    }

    /**
     * 记录一帧
     */
    public void recordFrame(long tick, Set<Integer> activeNeurons) {
        if (!recording)
            return;

        SpikeFrame frame = new SpikeFrame(tick - recordStartTick, activeNeurons);
        recordedFrames.add(frame);

        if (!activeNeurons.isEmpty()) {
            System.out.printf("  记录帧 %d: %s%n", recordedFrames.size() - 1, activeNeurons);
        }
    }

    /**
     * 重置回放位置
     */
    public void resetReplay() {
        replayIndex = 0;
    }

    /**
     * 获取当前回放帧（不前进）
     */
    public SpikeFrame peekReplayFrame() {
        if (replayIndex >= recordedFrames.size()) {
            return null;
        }
        return recordedFrames.get(replayIndex);
    }

    /**
     * 获取下一帧并前进
     */
    public SpikeFrame getNextReplayFrame() {
        if (replayIndex >= recordedFrames.size()) {
            return null;
        }
        return recordedFrames.get(replayIndex++);
    }

    /**
     * 检查是否还有更多帧
     */
    public boolean hasMoreFrames() {
        return replayIndex < recordedFrames.size();
    }

    /**
     * 计算两个序列的匹配度
     * 
     * @param actualOutput 实际输出序列
     * @return 匹配度 0.0 ~ 1.0
     */
    public double calculateMatchScore(List<Set<Integer>> actualOutput) {
        if (recordedFrames.isEmpty() || actualOutput.isEmpty()) {
            return 0.0;
        }

        int minLength = Math.min(recordedFrames.size(), actualOutput.size());
        double totalSimilarity = 0.0;

        for (int i = 0; i < minLength; i++) {
            SpikeFrame expected = recordedFrames.get(i);
            SpikeFrame actual = new SpikeFrame(i, actualOutput.get(i));
            totalSimilarity += expected.similarityTo(actual);
        }

        // 平均相似度
        double avgSimilarity = totalSimilarity / minLength;

        // 如果长度不匹配，进行惩罚
        double lengthPenalty = 1.0 - Math.abs(recordedFrames.size() - actualOutput.size())
                / (double) Math.max(recordedFrames.size(), actualOutput.size());

        return avgSimilarity * lengthPenalty;
    }

    /**
     * 计算节奏匹配度（基于脉冲间隔）
     * 
     * 只比较有脉冲的帧之间的时间间隔
     */
    public double calculateRhythmMatchScore(List<Set<Integer>> actualOutput) {
        List<Long> expectedIntervals = extractIntervals(recordedFrames);
        List<Long> actualIntervals = extractIntervalsFromOutput(actualOutput);

        if (expectedIntervals.isEmpty() || actualIntervals.isEmpty()) {
            return 0.0;
        }

        int minLength = Math.min(expectedIntervals.size(), actualIntervals.size());
        double totalScore = 0.0;

        for (int i = 0; i < minLength; i++) {
            long expected = expectedIntervals.get(i);
            long actual = actualIntervals.get(i);

            // 计算间隔的相似度（允许±1的误差）
            double diff = Math.abs(expected - actual);
            double similarity = Math.max(0, 1 - diff / Math.max(expected, 1));
            totalScore += similarity;
        }

        double avgScore = totalScore / minLength;

        // 间隔数量不匹配的惩罚
        double countPenalty = 1.0 - Math.abs(expectedIntervals.size() - actualIntervals.size())
                / (double) Math.max(expectedIntervals.size(), actualIntervals.size());

        return avgScore * countPenalty;
    }

    /**
     * 从帧列表提取脉冲间隔
     */
    private List<Long> extractIntervals(List<SpikeFrame> frames) {
        List<Long> intervals = new ArrayList<>();
        long lastSpikeTick = -1;

        for (SpikeFrame frame : frames) {
            if (!frame.isEmpty()) {
                if (lastSpikeTick >= 0) {
                    intervals.add(frame.getTick() - lastSpikeTick);
                }
                lastSpikeTick = frame.getTick();
            }
        }

        return intervals;
    }

    /**
     * 从输出列表提取脉冲间隔
     */
    private List<Long> extractIntervalsFromOutput(List<Set<Integer>> output) {
        List<Long> intervals = new ArrayList<>();
        long lastSpikeTick = -1;

        for (int i = 0; i < output.size(); i++) {
            if (!output.get(i).isEmpty()) {
                if (lastSpikeTick >= 0) {
                    intervals.add((long) (i - lastSpikeTick));
                }
                lastSpikeTick = i;
            }
        }

        return intervals;
    }

    // ============ Getters ============

    public int getRecordedLength() {
        return recordedFrames.size();
    }

    public List<SpikeFrame> getRecordedFrames() {
        return Collections.unmodifiableList(recordedFrames);
    }

    public boolean isRecording() {
        return recording;
    }

    public int getReplayIndex() {
        return replayIndex;
    }

    @Override
    public String toString() {
        return String.format("SequenceMemory[frames=%d, recording=%b, replayPos=%d]",
                recordedFrames.size(), recording, replayIndex);
    }
}
