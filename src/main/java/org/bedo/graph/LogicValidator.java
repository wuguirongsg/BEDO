package org.bedo.graph;

import java.util.*;

/**
 * 逻辑校验器 - 约束检查与合理性评估
 * 
 * 核心能力：
 * - 校验动作在上下文中的合理性
 * - 检测逻辑矛盾
 * - 评估决策的一致性
 */
public class LogicValidator {

    private final KnowledgeGraph graph;
    private final CausalReasoner reasoner;

    // 校验参数
    private double validationThreshold = 0.0; // 合理性阈值

    public LogicValidator(KnowledgeGraph graph) {
        this.graph = graph;
        this.reasoner = new CausalReasoner(graph);
    }

    /**
     * 校验动作在给定上下文中是否合理
     * 
     * @param context 当前上下文/场景
     * @param action  待执行的动作
     * @return 校验结果
     */
    public ValidationResult validateAction(String context, String action) {
        ValidationResult result = new ValidationResult(context, action);

        try {
            // 1. 直接关系检查
            double directScore = graph.validateAction(context, action);
            result.setDirectScore(directScore);

            // 2. 因果强度检查
            double causalStrength = reasoner.evaluateCausalStrength(context, action);
            result.setCausalScore(causalStrength);

            // 3. 矛盾检查
            List<String> conflicts = findConflicts(context, action);
            result.setConflicts(conflicts);

            // 4. 综合评分
            double finalScore = (directScore * 0.5) + (causalStrength * 0.3);
            if (!conflicts.isEmpty()) {
                finalScore -= 0.2 * conflicts.size();
            }
            result.setFinalScore(Math.max(-1.0, Math.min(1.0, finalScore)));

            // 5. 判断是否通过
            result.setValid(result.getFinalScore() >= validationThreshold);

        } catch (Exception e) {
            result.setError(e.getMessage());
            result.setValid(false);
        }

        return result;
    }

    /**
     * 查找动作与上下文的冲突
     */
    private List<String> findConflicts(String context, String action) {
        List<String> conflicts = new ArrayList<>();

        try {
            // 获取上下文禁止的动作
            List<GraphRelation> inhibitions = graph.getOutgoingRelations(
                    GraphNode.LABEL_EVENT, context);

            for (GraphRelation rel : inhibitions) {
                if (GraphRelation.TYPE_INHIBITS.equals(rel.getType()) ||
                        GraphRelation.TYPE_OPPOSES.equals(rel.getType())) {
                    if (rel.getTarget().getName().equals(action)) {
                        conflicts.add("上下文直接禁止此动作: " + rel);
                    }
                }
            }

            // 检查动作的前置条件
            List<GraphRelation> requirements = graph.getIncomingRelations(
                    GraphNode.LABEL_ACTION, action);

            for (GraphRelation rel : requirements) {
                if (GraphRelation.TYPE_REQUIRES.equals(rel.getType())) {
                    // 检查前置条件是否满足
                    boolean hasLink = graph.hasCausalLink(context, rel.getSource().getName());
                    if (!hasLink) {
                        conflicts.add("缺少前置条件: " + rel.getSource().getName());
                    }
                }
            }

        } catch (Exception e) {
            conflicts.add("校验错误: " + e.getMessage());
        }

        return conflicts;
    }

    /**
     * 批量校验多个动作
     */
    public List<ValidationResult> validateActions(String context, List<String> actions) {
        List<ValidationResult> results = new ArrayList<>();
        for (String action : actions) {
            results.add(validateAction(context, action));
        }

        // 按评分排序
        results.sort((a, b) -> Double.compare(b.getFinalScore(), a.getFinalScore()));
        return results;
    }

    /**
     * 选择最佳动作
     */
    public String selectBestAction(String context, List<String> candidates) {
        List<ValidationResult> results = validateActions(context, candidates);

        if (results.isEmpty()) {
            return null;
        }

        // 返回评分最高的有效动作
        for (ValidationResult result : results) {
            if (result.isValid()) {
                System.out.println(">>> [逻辑校验] 最佳动作: " + result.getAction() +
                        " (评分: " + String.format("%.2f", result.getFinalScore()) + ")");
                return result.getAction();
            }
        }

        // 如果没有有效动作，返回冲突最少的
        return results.get(0).getAction();
    }

    /**
     * 检测一组动作之间的矛盾
     */
    public List<String> detectContradictions(List<String> actions) {
        List<String> contradictions = new ArrayList<>();

        for (int i = 0; i < actions.size(); i++) {
            for (int j = i + 1; j < actions.size(); j++) {
                if (reasoner.areMutuallyExclusive(actions.get(i), actions.get(j))) {
                    contradictions.add(actions.get(i) + " 与 " + actions.get(j) + " 互斥");
                }
            }
        }

        return contradictions;
    }

    // ============ 配置 ============

    public void setValidationThreshold(double threshold) {
        this.validationThreshold = threshold;
    }

    /**
     * 校验结果
     */
    public static class ValidationResult {
        private final String context;
        private final String action;
        private boolean valid;
        private double directScore;
        private double causalScore;
        private double finalScore;
        private List<String> conflicts = new ArrayList<>();
        private String error;

        public ValidationResult(String context, String action) {
            this.context = context;
            this.action = action;
        }

        public String getContext() {
            return context;
        }

        public String getAction() {
            return action;
        }

        public boolean isValid() {
            return valid;
        }

        public void setValid(boolean valid) {
            this.valid = valid;
        }

        public double getDirectScore() {
            return directScore;
        }

        public void setDirectScore(double score) {
            this.directScore = score;
        }

        public double getCausalScore() {
            return causalScore;
        }

        public void setCausalScore(double score) {
            this.causalScore = score;
        }

        public double getFinalScore() {
            return finalScore;
        }

        public void setFinalScore(double score) {
            this.finalScore = score;
        }

        public List<String> getConflicts() {
            return conflicts;
        }

        public void setConflicts(List<String> conflicts) {
            this.conflicts = conflicts;
        }

        public String getError() {
            return error;
        }

        public void setError(String error) {
            this.error = error;
        }

        @Override
        public String toString() {
            return String.format("ValidationResult[action=%s, valid=%s, score=%.2f, conflicts=%d]",
                    action, valid, finalScore, conflicts.size());
        }
    }
}
