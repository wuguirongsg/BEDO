package org.bedo.config;

import java.io.*;
import java.util.Properties;

/**
 * BEDO 系统统一配置
 * 
 * 管理所有子系统的配置参数：
 * - 神经网络参数
 * - 外部服务连接
 * - 学习率和阈值
 */
public class BEDOConfig {

    private static BEDOConfig instance;
    private Properties properties;

    // ============ 神经网络配置 ============

    // 脑区大小
    private int sensoryNeuronCount = 64;
    private int associationNeuronCount = 128;
    private int executiveNeuronCount = 32;

    // 神经元参数
    private double firingThreshold = 30.0;
    private double restingPotential = -70.0;
    private double lateralInhibition = 5.0;

    // STDP 参数
    private double stdpLearningRate = 0.01;
    private double stdpDecayRate = 0.99;

    // ============ 代谢配置 ============

    private double initialEnergy = 100.0;
    private double basalConsumption = 0.1;
    private double spikeConsumption = 0.5;
    private double rewardEnergy = 10.0;
    private double punishmentEnergy = 5.0;

    // ============ Milvus 配置 ============

    private String milvusHost = "localhost";
    private int milvusPort = 19530;
    private String milvusCollection = "bedo_memory_v3";
    private int vectorDimension = 3072;

    // ============ Neo4j 配置 ============

    private String neo4jUri = "bolt://localhost:7687";
    private String neo4jUsername = "neo4j";
    private String neo4jPassword = "12345678";

    // ============ Gemini 配置 ============

    private String geminiApiKey = ""; // "[GCP_API_KEY]"; // 需要设置
    private String geminiModel = "gemini-2.0-flash";
    private String embeddingModel = "gemini-embedding-001";

    // ============ 记忆配置 ============

    private double memoryRealityWeight = 0.6;
    private double memoryRecallWeight = 0.4;
    private double memoryDecayRate = 0.99;
    private double memoryDeathThreshold = 0.1;
    private double consolidationThreshold = 10.0;

    // ============ 推理配置 ============

    private int maxCausalSearchDepth = 5;
    private double minPathConfidence = 0.3;
    private double actionValidationThreshold = 0.0;

    private BEDOConfig() {
        this.properties = new Properties();
    }

    /**
     * 获取单例实例
     */
    public static synchronized BEDOConfig getInstance() {
        if (instance == null) {
            instance = new BEDOConfig();
        }
        return instance;
    }

    /**
     * 从文件加载配置
     */
    public void loadFromFile(String filePath) throws IOException {
        try (InputStream input = new FileInputStream(filePath)) {
            properties.load(input);
            applyProperties();
        }
    }

    /**
     * 从环境变量加载
     */
    public void loadFromEnvironment() {
        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey != null && !apiKey.isEmpty()) {
            this.geminiApiKey = apiKey;
        }

        String milvusHostEnv = System.getenv("MILVUS_HOST");
        if (milvusHostEnv != null) {
            this.milvusHost = milvusHostEnv;
        }

        String neo4jUriEnv = System.getenv("NEO4J_URI");
        if (neo4jUriEnv != null) {
            this.neo4jUri = neo4jUriEnv;
        }

        String neo4jPassEnv = System.getenv("NEO4J_PASSWORD");
        if (neo4jPassEnv != null) {
            this.neo4jPassword = neo4jPassEnv;
        }
    }

    /**
     * 应用 Properties 到字段
     */
    private void applyProperties() {
        // 神经网络
        sensoryNeuronCount = getInt("snn.sensory.count", sensoryNeuronCount);
        associationNeuronCount = getInt("snn.association.count", associationNeuronCount);
        executiveNeuronCount = getInt("snn.executive.count", executiveNeuronCount);
        firingThreshold = getDouble("snn.firing.threshold", firingThreshold);
        stdpLearningRate = getDouble("snn.stdp.learningRate", stdpLearningRate);

        // 代谢
        initialEnergy = getDouble("metabolism.initial.energy", initialEnergy);
        basalConsumption = getDouble("metabolism.basal.consumption", basalConsumption);

        // Milvus
        milvusHost = getString("milvus.host", milvusHost);
        milvusPort = getInt("milvus.port", milvusPort);
        milvusCollection = getString("milvus.collection", milvusCollection);
        vectorDimension = getInt("milvus.vector.dimension", vectorDimension);

        // Neo4j
        neo4jUri = getString("neo4j.uri", neo4jUri);
        neo4jUsername = getString("neo4j.username", neo4jUsername);
        neo4jPassword = getString("neo4j.password", neo4jPassword);

        // Gemini
        geminiApiKey = getString("gemini.apiKey", geminiApiKey);
        geminiModel = getString("gemini.model", geminiModel);

        // 记忆
        memoryRealityWeight = getDouble("memory.reality.weight", memoryRealityWeight);
        memoryRecallWeight = getDouble("memory.recall.weight", memoryRecallWeight);
        memoryDecayRate = getDouble("memory.decay.rate", memoryDecayRate);
    }

    private int getInt(String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value != null) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                // 返回默认值
            }
        }
        return defaultValue;
    }

    private double getDouble(String key, double defaultValue) {
        String value = properties.getProperty(key);
        if (value != null) {
            try {
                return Double.parseDouble(value);
            } catch (NumberFormatException e) {
                // 返回默认值
            }
        }
        return defaultValue;
    }

    private String getString(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    /**
     * 保存配置到文件
     */
    public void saveToFile(String filePath) throws IOException {
        Properties toSave = new Properties();

        // 神经网络
        toSave.setProperty("snn.sensory.count", String.valueOf(sensoryNeuronCount));
        toSave.setProperty("snn.association.count", String.valueOf(associationNeuronCount));
        toSave.setProperty("snn.executive.count", String.valueOf(executiveNeuronCount));
        toSave.setProperty("snn.firing.threshold", String.valueOf(firingThreshold));
        toSave.setProperty("snn.stdp.learningRate", String.valueOf(stdpLearningRate));

        // Milvus
        toSave.setProperty("milvus.host", milvusHost);
        toSave.setProperty("milvus.port", String.valueOf(milvusPort));
        toSave.setProperty("milvus.collection", milvusCollection);

        // Neo4j
        toSave.setProperty("neo4j.uri", neo4jUri);
        toSave.setProperty("neo4j.username", neo4jUsername);

        // Gemini
        toSave.setProperty("gemini.model", geminiModel);

        try (OutputStream output = new FileOutputStream(filePath)) {
            toSave.store(output, "BEDO Configuration");
        }
    }

    /**
     * 打印配置摘要
     */
    public void printSummary() {
        System.out.println("=== BEDO 配置 ===");
        System.out.println("【神经网络】");
        System.out.printf("  感知神经元: %d, 联想神经元: %d, 执行神经元: %d%n",
                sensoryNeuronCount, associationNeuronCount, executiveNeuronCount);
        System.out.printf("  发放阈值: %.1f, STDP学习率: %.4f%n", firingThreshold, stdpLearningRate);

        System.out.println("【外部服务】");
        System.out.printf("  Milvus: %s:%d/%s%n", milvusHost, milvusPort, milvusCollection);
        System.out.printf("  Neo4j: %s (user: %s)%n", neo4jUri, neo4jUsername);
        System.out.printf("  Gemini: %s (key: %s)%n", geminiModel,
                geminiApiKey.isEmpty() ? "未配置" : "已配置");

        System.out.println("【记忆参数】");
        System.out.printf("  现实权重: %.2f, 记忆权重: %.2f%n", memoryRealityWeight, memoryRecallWeight);
        System.out.println("================");
    }

    // ============ Getters ============

    public int getSensoryNeuronCount() {
        return sensoryNeuronCount;
    }

    public int getAssociationNeuronCount() {
        return associationNeuronCount;
    }

    public int getExecutiveNeuronCount() {
        return executiveNeuronCount;
    }

    public double getFiringThreshold() {
        return firingThreshold;
    }

    public double getRestingPotential() {
        return restingPotential;
    }

    public double getLateralInhibition() {
        return lateralInhibition;
    }

    public double getStdpLearningRate() {
        return stdpLearningRate;
    }

    public double getStdpDecayRate() {
        return stdpDecayRate;
    }

    public double getInitialEnergy() {
        return initialEnergy;
    }

    public double getBasalConsumption() {
        return basalConsumption;
    }

    public double getSpikeConsumption() {
        return spikeConsumption;
    }

    public double getRewardEnergy() {
        return rewardEnergy;
    }

    public double getPunishmentEnergy() {
        return punishmentEnergy;
    }

    public String getMilvusHost() {
        return milvusHost;
    }

    public int getMilvusPort() {
        return milvusPort;
    }

    public String getMilvusCollection() {
        return milvusCollection;
    }

    public int getVectorDimension() {
        return vectorDimension;
    }

    public String getNeo4jUri() {
        return neo4jUri;
    }

    public String getNeo4jUsername() {
        return neo4jUsername;
    }

    public String getNeo4jPassword() {
        return neo4jPassword;
    }

    public String getGeminiApiKey() {
        return geminiApiKey;
    }

    public String getGeminiModel() {
        return geminiModel;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public double getMemoryRealityWeight() {
        return memoryRealityWeight;
    }

    public double getMemoryRecallWeight() {
        return memoryRecallWeight;
    }

    public double getMemoryDecayRate() {
        return memoryDecayRate;
    }

    public double getMemoryDeathThreshold() {
        return memoryDeathThreshold;
    }

    public double getConsolidationThreshold() {
        return consolidationThreshold;
    }

    public int getMaxCausalSearchDepth() {
        return maxCausalSearchDepth;
    }

    public double getMinPathConfidence() {
        return minPathConfidence;
    }

    public double getActionValidationThreshold() {
        return actionValidationThreshold;
    }

    // ============ Setters ============

    public void setGeminiApiKey(String apiKey) {
        this.geminiApiKey = apiKey;
    }

    public void setMilvusHost(String host) {
        this.milvusHost = host;
    }

    public void setMilvusPort(int port) {
        this.milvusPort = port;
    }

    public void setNeo4jUri(String uri) {
        this.neo4jUri = uri;
    }

    public void setNeo4jPassword(String password) {
        this.neo4jPassword = password;
    }

    public void setVectorDimension(int dim) {
        this.vectorDimension = dim;
    }
}
