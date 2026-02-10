package org.bedo.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.bedo.core.Synapse;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 脑状态持久化 - 保存进化经验
 * 
 * 将突触权重和系统状态保存到文件，实现：
 * - 经验的跨会话延续
 * - 学习成果的持久化
 * - 系统状态的恢复
 * 
 * 类比：这是数字生物的"基因库"和"长期记忆"
 */
public class BrainPersistence {

    private final ObjectMapper objectMapper;
    private final String storagePath;

    /**
     * 创建持久化管理器（使用默认路径）
     */
    public BrainPersistence() {
        this("./brain_data");
    }

    /**
     * 创建持久化管理器
     * 
     * @param storagePath 存储目录路径
     */
    public BrainPersistence(String storagePath) {
        this.storagePath = storagePath;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);

        // 确保存储目录存在
        File dir = new File(storagePath);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /**
     * 保存突触权重
     * 
     * @param synapses 突触列表
     * @param filename 文件名（不含扩展名）
     */
    public void saveWeights(List<Synapse> synapses, String filename) throws IOException {
        List<WeightRecord> records = new ArrayList<>();

        for (Synapse s : synapses) {
            if (!s.isDead()) {
                WeightRecord record = new WeightRecord();
                record.id = s.getId();
                record.sourceId = s.getSource().getId();
                record.targetId = s.getTarget().getId();
                record.weight = s.getWeight();
                record.accumulatedFitness = s.getAccumulatedFitness();
                records.add(record);
            }
        }

        File file = new File(storagePath, filename + ".json");
        objectMapper.writeValue(file, records);

        System.out.println(">>> 已保存 " + records.size() + " 个突触权重到 " + file.getAbsolutePath());
    }

    /**
     * 加载突触权重
     * 
     * @param filename 文件名（不含扩展名）
     * @return 权重记录列表
     */
    public List<WeightRecord> loadWeights(String filename) throws IOException {
        File file = new File(storagePath, filename + ".json");

        if (!file.exists()) {
            System.out.println(">>> 未找到权重文件: " + file.getAbsolutePath());
            return new ArrayList<>();
        }

        WeightRecord[] records = objectMapper.readValue(file, WeightRecord[].class);
        System.out.println(">>> 已加载 " + records.length + " 个突触权重");

        return Arrays.asList(records);
    }

    /**
     * 将加载的权重应用到突触
     * 
     * @param synapses 现有突触列表
     * @param records  加载的权重记录
     */
    public void applyWeights(List<Synapse> synapses, List<WeightRecord> records) {
        Map<String, WeightRecord> recordMap = new HashMap<>();
        for (WeightRecord r : records) {
            recordMap.put(r.id, r);
        }

        int applied = 0;
        for (Synapse s : synapses) {
            WeightRecord record = recordMap.get(s.getId());
            if (record != null) {
                s.setWeight(record.weight);
                applied++;
            }
        }

        System.out.println(">>> 已应用 " + applied + " 个权重 (共 " + records.size() + " 条记录)");
    }

    /**
     * 保存完整的系统状态
     */
    public void saveSystemState(SystemState state, String filename) throws IOException {
        File file = new File(storagePath, filename + "_state.json");
        objectMapper.writeValue(file, state);
        System.out.println(">>> 已保存系统状态到 " + file.getAbsolutePath());
    }

    /**
     * 加载系统状态
     */
    public SystemState loadSystemState(String filename) throws IOException {
        File file = new File(storagePath, filename + "_state.json");

        if (!file.exists()) {
            return null;
        }

        return objectMapper.readValue(file, SystemState.class);
    }

    /**
     * 列出所有保存的脑状态文件
     */
    public List<String> listSavedBrains() {
        List<String> brains = new ArrayList<>();
        File dir = new File(storagePath);

        if (dir.exists() && dir.isDirectory()) {
            for (File file : Objects.requireNonNull(dir.listFiles())) {
                if (file.getName().endsWith(".json") && !file.getName().endsWith("_state.json")) {
                    brains.add(file.getName().replace(".json", ""));
                }
            }
        }

        return brains;
    }

    /**
     * 删除保存的脑状态
     */
    public boolean deleteBrain(String filename) {
        File weightFile = new File(storagePath, filename + ".json");
        File stateFile = new File(storagePath, filename + "_state.json");

        boolean deleted = false;
        if (weightFile.exists()) {
            deleted = weightFile.delete();
        }
        if (stateFile.exists()) {
            deleted = stateFile.delete() || deleted;
        }

        return deleted;
    }

    /**
     * 权重记录
     */
    public static class WeightRecord {
        public String id;
        public String sourceId;
        public String targetId;
        public double weight;
        public double accumulatedFitness;
    }

    /**
     * 系统状态记录
     */
    public static class SystemState {
        public long tick;
        public int totalSpikes;
        public double energy;
        public int generationCount;
        public int totalPruned;
        public double lastAvgFitness;
        public Date savedAt;

        public SystemState() {
            this.savedAt = new Date();
        }
    }
}
