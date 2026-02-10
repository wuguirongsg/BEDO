package org.bedo.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Gemini API 客户端 - BEDO 的外脑顾问
 * 
 * 提供能力：
 * - 文本生成
 * - Embedding 向量生成
 * - 语义理解
 */
public class GeminiClient {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String DEFAULT_MODEL = "gemini-2.0-flash";
    private static final String EMBEDDING_MODEL = "gemini-embedding-001";

    private final String apiKey;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    // 默认向量维度
    private int embeddingDimension = 768;

    public GeminiClient(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 生成文本响应
     * 
     * @param prompt 提示词
     * @return 生成的文本
     */
    public String generateText(String prompt) throws IOException {
        // 尝试多个模型
        String[] models = { DEFAULT_MODEL, "gemini-2.0-flash-lite", "gemini-1.5-flash" };
        IOException lastError = null;

        for (String model : models) {
            try {
                return generateTextWithModel(prompt, model);
            } catch (IOException e) {
                lastError = e;
                System.err.println(">>> [Gemini] 模型 " + model + " 失败: " + e.getMessage());
            }
        }

        throw lastError != null ? lastError : new IOException("所有模型都失败");
    }

    /**
     * 使用指定模型生成文本
     */
    public String generateText(String prompt, String model) throws IOException {
        return generateTextWithModel(prompt, model);
    }

    private String generateTextWithModel(String prompt, String model) throws IOException {
        String url = String.format("%s/models/%s:generateContent?key=%s", BASE_URL, model, apiKey);

        String requestBody = String.format(
                "{\"contents\":[{\"parts\":[{\"text\":\"%s\"}]}]}",
                escapeJson(prompt));

        Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(requestBody, MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "";

            if (!response.isSuccessful()) {
                // 输出详细错误信息
                throw new IOException("Gemini API 调用失败: " + response.code() + " " + response.message() +
                        "\n响应: " + responseBody.substring(0, Math.min(200, responseBody.length())));
            }

            JsonNode root = objectMapper.readTree(responseBody);

            // 解析响应
            JsonNode candidates = root.get("candidates");
            if (candidates != null && candidates.size() > 0) {
                JsonNode content = candidates.get(0).get("content");
                if (content != null) {
                    JsonNode parts = content.get("parts");
                    if (parts != null && parts.size() > 0) {
                        return parts.get(0).get("text").asText();
                    }
                }
            }

            return "";
        }
    }

    /**
     * 生成文本的 Embedding 向量
     * 
     * @param text 输入文本
     * @return 向量表示
     */
    public float[] generateEmbedding(String text) throws IOException {
        String url = String.format("%s/models/%s:embedContent?key=%s", BASE_URL, EMBEDDING_MODEL, apiKey);

        String requestBody = String.format(
                "{\"model\":\"models/%s\",\"content\":{\"parts\":[{\"text\":\"%s\"}]}}",
                EMBEDDING_MODEL, escapeJson(text));

        Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(requestBody, MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Embedding API 调用失败: " + response.code() + " " + response.message());
            }

            String responseBody = response.body().string();
            JsonNode root = objectMapper.readTree(responseBody);

            // 解析 embedding
            JsonNode embedding = root.get("embedding");
            if (embedding != null) {
                JsonNode values = embedding.get("values");
                if (values != null && values.isArray()) {
                    float[] vector = new float[values.size()];
                    for (int i = 0; i < values.size(); i++) {
                        vector[i] = (float) values.get(i).asDouble();
                    }
                    embeddingDimension = vector.length;
                    return vector;
                }
            }

            // 返回零向量作为后备
            return new float[embeddingDimension];
        }
    }

    /**
     * 语义理解：将自然语言转换为结构化意图
     */
    public String parseIntent(String userInput) throws IOException {
        String prompt = String.format(
                "分析以下用户输入，提取意图和关键实体。以JSON格式返回，包含 intent 和 entities 字段。\n\n用户输入：%s",
                userInput);

        return generateText(prompt);
    }

    /**
     * 将 SNN 脉冲模式翻译为自然语言
     */
    public String translateSpikesToText(String spikeDescription) throws IOException {
        String prompt = String.format(
                "你是一个神经网络解释器。以下是 SNN 的活动描述，请将其翻译成简洁的自然语言响应：\n\n%s",
                spikeDescription);

        return generateText(prompt);
    }

    /**
     * 知识增强：基于问题查询知识
     */
    public String queryKnowledge(String question, String context) throws IOException {
        String prompt = String.format(
                "基于以下上下文回答问题。如果上下文不足，请明确说明。\n\n上下文：%s\n\n问题：%s",
                context, question);

        return generateText(prompt);
    }

    /**
     * 转义 JSON 字符串
     */
    private String escapeJson(String text) {
        return text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * 获取当前 Embedding 维度
     */
    public int getEmbeddingDimension() {
        return embeddingDimension;
    }

    /**
     * 关闭客户端
     */
    public void close() {
        httpClient.dispatcher().executorService().shutdown();
        httpClient.connectionPool().evictAll();
    }
}
