package org.bedo.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.*;

/**
 * 实体提取器 - 从对话中提取关键信息
 * 
 * 使用 LLM 从对话文本中提取结构化的实体信息，
 * 用于存入知识图谱实现长期记忆。
 * 
 * 提取的实体类型：
 * - 名称 (NAME): 人名、昵称、称呼
 * - 偏好 (PREFERENCE): 喜好、习惯
 * - 事实 (FACT): 一般性陈述
 * - 关系 (RELATION): 人或物之间的关系
 */
public class EntityExtractor {

    private final GeminiClient gemini;
    private final ObjectMapper objectMapper;

    /**
     * 提取的实体
     */
    public static class Entity {
        private final String type; // 实体类型
        private final String subject; // 主体
        private final String predicate; // 谓词/关系
        private final String object; // 客体/值
        private final double confidence;// 置信度

        public Entity(String type, String subject, String predicate, String object, double confidence) {
            this.type = type;
            this.subject = subject;
            this.predicate = predicate;
            this.object = object;
            this.confidence = confidence;
        }

        public String getType() {
            return type;
        }

        public String getSubject() {
            return subject;
        }

        public String getPredicate() {
            return predicate;
        }

        public String getObject() {
            return object;
        }

        public double getConfidence() {
            return confidence;
        }

        @Override
        public String toString() {
            return String.format("(%s)-[%s]->(%s) [%s, %.2f]",
                    subject, predicate, object, type, confidence);
        }
    }

    public EntityExtractor(GeminiClient gemini) {
        this.gemini = gemini;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 从对话中提取实体
     * 
     * @param userMessage      用户消息
     * @param assistantMessage 助手回复
     * @return 提取的实体列表
     */
    public List<Entity> extractFromConversation(String userMessage, String assistantMessage) {
        String prompt = buildExtractionPrompt(userMessage, assistantMessage);

        try {
            String response = gemini.generateText(prompt);
            return parseEntities(response);
        } catch (IOException e) {
            System.err.println(">>> [实体提取] 失败: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 从单条消息提取实体
     */
    public List<Entity> extractFromMessage(String message) {
        return extractFromConversation(message, "");
    }

    /**
     * 构建提取提示词
     */
    private String buildExtractionPrompt(String userMessage, String assistantMessage) {
        return """
                你是一个信息提取助手。请从以下对话中提取关键信息，输出 JSON 格式。

                对话内容：
                用户: %s
                助手: %s

                请提取以下类型的信息（如果存在）：
                1. NAME: 名称、昵称、称呼（如"叫我小明"、"我是张三"）
                2. PREFERENCE: 偏好、喜好（如"我喜欢吃苹果"）
                3. FACT: 事实陈述（如"今天是周一"）
                4. RELATION: 关系（如"他是我的朋友"）

                JSON 格式：
                {
                  "entities": [
                    {
                      "type": "NAME",
                      "subject": "BEDO",
                      "predicate": "HAS_NAME",
                      "object": "小b",
                      "confidence": 0.95
                    }
                  ]
                }

                如果没有可提取的信息，返回 {"entities": []}
                只返回 JSON，不要其他内容。
                """.formatted(userMessage, assistantMessage);
    }

    /**
     * 解析 LLM 返回的实体
     */
    private List<Entity> parseEntities(String response) {
        List<Entity> entities = new ArrayList<>();

        try {
            // 提取 JSON 部分
            String json = extractJson(response);
            if (json == null) {
                return entities;
            }

            JsonNode root = objectMapper.readTree(json);
            JsonNode entitiesNode = root.get("entities");

            if (entitiesNode != null && entitiesNode.isArray()) {
                for (JsonNode node : entitiesNode) {
                    String type = getTextOrDefault(node, "type", "FACT");
                    String subject = getTextOrDefault(node, "subject", "");
                    String predicate = getTextOrDefault(node, "predicate", "RELATES_TO");
                    String object = getTextOrDefault(node, "object", "");
                    double confidence = node.has("confidence") ? node.get("confidence").asDouble() : 0.5;

                    if (!subject.isEmpty() && !object.isEmpty()) {
                        entities.add(new Entity(type, subject, predicate, object, confidence));
                    }
                }
            }
        } catch (Exception e) {
            System.err.println(">>> [实体提取] JSON 解析失败: " + e.getMessage());
        }

        return entities;
    }

    /**
     * 从响应中提取 JSON
     */
    private String extractJson(String response) {
        // 尝试直接解析
        response = response.trim();

        // 移除可能的 markdown 代码块
        if (response.startsWith("```json")) {
            response = response.substring(7);
        } else if (response.startsWith("```")) {
            response = response.substring(3);
        }
        if (response.endsWith("```")) {
            response = response.substring(0, response.length() - 3);
        }

        // 找到第一个 { 和最后一个 }
        int start = response.indexOf('{');
        int end = response.lastIndexOf('}');

        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }

        return null;
    }

    private String getTextOrDefault(JsonNode node, String field, String defaultValue) {
        return node.has(field) ? node.get(field).asText() : defaultValue;
    }

    /**
     * 将实体转换为 Neo4j Cypher 语句
     */
    public String toCypher(Entity entity) {
        // 标准化谓词
        String predicate = entity.getPredicate().toUpperCase().replace(" ", "_");

        return String.format(
                "MERGE (s:Entity {name: '%s'}) " +
                        "MERGE (o:Entity {name: '%s'}) " +
                        "MERGE (s)-[r:%s {type: '%s', confidence: %f}]->(o)",
                escapeString(entity.getSubject()),
                escapeString(entity.getObject()),
                predicate,
                entity.getType(),
                entity.getConfidence());
    }

    private String escapeString(String s) {
        return s.replace("'", "\\'");
    }
}
