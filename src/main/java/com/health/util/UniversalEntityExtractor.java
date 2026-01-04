package com.health.util;

import com.hankcs.hanlp.HanLP;
import com.hankcs.hanlp.seg.common.Term;
import com.health.domain.Entity;
import com.health.domain.EntityRelation;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通用医疗实体提取工具（全版本兼容版）
 * 核心：无词典依赖 + 语义识别 + 合理关系构建 + 兼容所有HanLP版本
 */
@Slf4j
@Component
public class UniversalEntityExtractor {
    // ========== 实体类型 ==========
    public static final String TYPE_DISEASE = "疾病";
    public static final String TYPE_SYMPTOM = "症状";
    public static final String TYPE_FOOD = "食材";
    public static final String TYPE_RECIPE = "食谱";
    public static final String TYPE_TREATMENT = "治疗方法";
    public static final String TYPE_FORBIDDEN = "禁忌";

    // ========== 1. 通用化实体映射（不依赖词典） ==========
    private static final Map<String, String> NER_ENTITY_MAPPING = Collections.unmodifiableMap(new HashMap<String, String>() {{
        put("疾病", TYPE_DISEASE);
        put("症状", TYPE_SYMPTOM);
        put("食物", TYPE_FOOD);
        put("治疗", TYPE_TREATMENT);
        put("药品", TYPE_TREATMENT);
    }});

    // ========== 2. 弱规则配置（避免硬过滤） ==========
    private static final Map<String, List<String>> CONTENT_BLOCK_KEYWORDS = Collections.unmodifiableMap(new HashMap<String, List<String>>() {{
        put(TYPE_SYMPTOM, Arrays.asList("症状", "临床表现", "体征", "症状表现"));
        put(TYPE_FOOD, Arrays.asList("宜吃", "推荐食材", "食疗食材"));
        put(TYPE_TREATMENT, Arrays.asList("治疗", "疗法", "用药", "手术"));
        put(TYPE_FORBIDDEN, Arrays.asList("禁忌", "忌吃", "避免"));
    }});

    // 无效字符正则（仅清理符号，不清理词汇）
    private static final Pattern INVALID_SYMBOLS = Pattern.compile("[\\p{Punct}\\p{Space}\\d①②③④⑤]+");
    // 实体长度阈值
    private static final int MIN_ENTITY_LENGTH = 2;
    private static final int MAX_ENTITY_LENGTH = 15;

    // ========== 3. 医疗关系类型定义 ==========
    private static final Map<String, String> RELATION_TYPE_MAPPING = Collections.unmodifiableMap(new HashMap<String, String>() {{
        put(TYPE_SYMPTOM, "伴随症状");
        put(TYPE_FOOD, "推荐食材");
        put(TYPE_TREATMENT, "治疗方式");
        put(TYPE_FORBIDDEN, "禁忌事项");
    }});

    static {
        // 移除对SEGMENT的依赖，改用HanLP全局配置（兼容所有版本）
        HanLP.Config.ShowTermNature = true;
        log.info("通用医疗实体提取器初始化完成（全版本兼容）");
    }

    // ========== 4. 线程变量 ==========
    private final ThreadLocal<Map<String, Entity>> entityMap = ThreadLocal.withInitial(HashMap::new);
    private final ThreadLocal<Map<String, String>> entityIdMap = ThreadLocal.withInitial(HashMap::new);
    private final ThreadLocal<List<EntityRelation>> relationList = ThreadLocal.withInitial(ArrayList::new);
    private final ThreadLocal<AtomicInteger> relationIdCounter = ThreadLocal.withInitial(() -> new AtomicInteger(1));

    /**
     * 核心入口：通用提取医疗实体和关系
     */
    public ExtractResult extract(String crawlerText, String mainDiseaseName) {
        if (StringUtils.isBlank(crawlerText) || StringUtils.isBlank(mainDiseaseName)) {
            log.error("提取失败：输入文本或疾病名为空");
            return new ExtractResult(Collections.emptyList(), Collections.emptyList());
        }

        resetThreadLocal();

        try {
            // 1. 轻量级文本预处理
            String cleanText = lightweightPreprocess(crawlerText);

            // 2. 初始化主疾病实体
            initMainDiseaseEntity(mainDiseaseName.trim());

            // 3. 分块提取实体
            extractEntitiesByContentBlock(cleanText);

            // 4. 构建合理关系
            buildReasonableRelations(mainDiseaseName);

            // 去重返回
            List<Entity> finalEntities = removeDuplicateEntities(new ArrayList<>(entityMap.get().values()));
            List<EntityRelation> finalRelations = removeDuplicateRelations(relationList.get());

            log.info("通用提取完成：有效实体{}个，有效关系{}个", finalEntities.size(), finalRelations.size());
            return new ExtractResult(Collections.unmodifiableList(finalEntities), Collections.unmodifiableList(finalRelations));
        } finally {
            releaseThreadLocal();
        }
    }

    /**
     * 轻量级文本预处理：只清理符号，不破坏语义
     */
    private String lightweightPreprocess(String rawText) {
        if (StringUtils.isBlank(rawText)) return "";
        // 1. 移除无效符号和数字
        String cleanText = INVALID_SYMBOLS.matcher(rawText).replaceAll("");
        // 2. 合并换行符，保留句子结构
        cleanText = cleanText.replaceAll("\\n+", "。").trim();
        return cleanText;
    }

    /**
     * 按内容块提取实体：定位不同类型的文本区域
     */
    private void extractEntitiesByContentBlock(String cleanText) {
        for (Map.Entry<String, List<String>> entry : CONTENT_BLOCK_KEYWORDS.entrySet()) {
            String entityType = entry.getKey();
            List<String> blockKeywords = entry.getValue();

            // 定位当前类型的文本块
            List<String> targetTextBlocks = locateContentBlocks(cleanText, blockKeywords);
            if (targetTextBlocks.isEmpty()) continue;

            // 对每个文本块进行实体识别
            for (String block : targetTextBlocks) {
                recognizeEntities(block, entityType);
            }
        }
    }

    /**
     * 定位目标内容块：根据关键词截取相关文本片段
     */
    private List<String> locateContentBlocks(String cleanText, List<String> keywords) {
        List<String> blocks = new ArrayList<>();
        String regex = "(" + String.join("|", keywords) + ")[:：]([^。！？]+)";
        Matcher matcher = Pattern.compile(regex).matcher(cleanText);

        while (matcher.find()) {
            blocks.add(matcher.group(2).trim());
        }

        // 兜底：未匹配到关键词则取全文
        if (blocks.isEmpty()) {
            blocks.add(cleanText);
        }
        return blocks;
    }

    /**
     * 通用实体识别：完全不依赖SEGMENT，兼容所有HanLP版本
     */
    private void recognizeEntities(String textBlock, String expectedType) {
        // 使用HanLP最基础的分词接口（所有版本都支持）
        List<Term> termList = HanLP.segment(textBlock);

        for (Term term : termList) {
            String entityName = term.word.trim();
            String natureStr = term.nature.toString();

            // 基础过滤：长度合法 + 非空
            if (StringUtils.isBlank(entityName)
                    || entityName.length() < MIN_ENTITY_LENGTH
                    || entityName.length() > MAX_ENTITY_LENGTH) {
                continue;
            }

            // 智能判断实体类型
            String entityType = judgeEntityType(entityName, natureStr, expectedType);
            if (StringUtils.isNotBlank(entityType)) {
                addEntity(entityName, entityType);
            }
        }
    }

    /**
     * 智能判断实体类型：基于语义+预期类型
     */
    private String judgeEntityType(String entityName, String natureStr, String expectedType) {
        // 1. 优先匹配NER标签
        if (NER_ENTITY_MAPPING.containsKey(natureStr)) {
            return NER_ENTITY_MAPPING.get(natureStr);
        }

        // 2. 基于关键词语义判断（核心通用逻辑）
        if (expectedType.equals(TYPE_SYMPTOM) && isSymptomSemantic(entityName)) {
            return TYPE_SYMPTOM;
        } else if (expectedType.equals(TYPE_FOOD) && isFoodSemantic(entityName)) {
            return TYPE_FOOD;
        } else if (expectedType.equals(TYPE_TREATMENT) && isTreatmentSemantic(entityName)) {
            return TYPE_TREATMENT;
        } else if (expectedType.equals(TYPE_FORBIDDEN)) {
            return TYPE_FORBIDDEN;
        }

        // 3. 兜底返回预期类型
        return expectedType;
    }

    /**
     * 语义判断：是否为症状类词汇
     */
    private boolean isSymptomSemantic(String word) {
        String[] symptomKeywords = {"痛", "胀", "晕", "麻", "痒", "咳", "喘", "吐", "泻", "烧", "肿", "汗", "乏", "热", "盗汗"};
        for (String kw : symptomKeywords) {
            if (word.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 语义判断：是否为食材类词汇
     */
    private boolean isFoodSemantic(String word) {
        String[] foodKeywords = {"米", "面", "菜", "肉", "蛋", "奶", "果", "蔬", "鱼", "虾", "豆", "菇", "汤", "食材", "食物"};
        for (String kw : foodKeywords) {
            if (word.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 语义判断：是否为治疗类词汇
     */
    private boolean isTreatmentSemantic(String word) {
        String[] treatmentKeywords = {"药", "手术", "疗", "治", "针", "剂", "片", "胶囊", "输液", "放疗", "化疗", "疗法"};
        for (String kw : treatmentKeywords) {
            if (word.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 构建合理的医疗关系
     */
    private void buildReasonableRelations(String mainDiseaseName) {
        Entity mainDisease = getMainDiseaseEntity(mainDiseaseName);
        if (mainDisease == null) return;
        int mainDiseaseId = getIdAsInt(TYPE_DISEASE + "_" + mainDiseaseName);

        // 按实体类型分组构建关系
        Map<String, List<Entity>> type2Entities = groupEntitiesByType();
        for (Map.Entry<String, List<Entity>> entry : type2Entities.entrySet()) {
            String entityType = entry.getKey();
            List<Entity> entities = entry.getValue();

            if (TYPE_DISEASE.equals(entityType)) continue;

            // 匹配合理的关系类型
            String relationType = RELATION_TYPE_MAPPING.getOrDefault(entityType, "关联");
            for (Entity entity : entities) {
                int targetId = getIdAsInt(entityType + "_" + entity.getName());
                addRelation(mainDisease, mainDiseaseId, entity, targetId, relationType);
            }
        }
    }

    // ========== 基础工具方法 ==========
    private void initMainDiseaseEntity(String diseaseName) {
        String uniqueKey = TYPE_DISEASE + "_" + diseaseName;
        if (entityMap.get().containsKey(uniqueKey)) return;

        String diseaseId = UUID.randomUUID().toString().replace("-", "");
        Entity diseaseEntity = new Entity();
        diseaseEntity.setId(diseaseId);
        diseaseEntity.setName(diseaseName);
        diseaseEntity.setType(TYPE_DISEASE);
        diseaseEntity.setDesc(String.format("【主疾病】%s", diseaseName));

        entityMap.get().put(uniqueKey, diseaseEntity);
        entityIdMap.get().put(uniqueKey, diseaseId);
        log.debug("初始化主疾病实体：{}", diseaseName);
    }

    private void addEntity(String name, String entityType) {
        String uniqueKey = entityType + "_" + name;
        if (entityMap.get().containsKey(uniqueKey)) return;

        String entityId = UUID.randomUUID().toString().replace("-", "");
        Entity entity = new Entity();
        entity.setId(entityId);
        entity.setName(name);
        entity.setType(entityType);
        entity.setDesc(String.format("【通用提取】%s：%s", entityType, name));

        entityMap.get().put(uniqueKey, entity);
        entityIdMap.get().put(uniqueKey, entityId);
        log.debug("提取实体：{} - {}", entityType, name);
    }

    private void addRelation(Entity source, int sourceId, Entity target, int targetId, String relType) {
        EntityRelation relation = new EntityRelation();
        relation.setId(relationIdCounter.get().getAndIncrement());
        relation.setSourceId(sourceId);
        relation.setTargetId(targetId);
        relation.setRelType(relType);
        relation.setDescription(String.format("%s %s %s", source.getName(), relType, target.getName()));

        relationList.get().add(relation);
    }

    private Map<String, List<Entity>> groupEntitiesByType() {
        Map<String, List<Entity>> type2Entities = new HashMap<>();
        for (Entity entity : entityMap.get().values()) {
            type2Entities.computeIfAbsent(entity.getType(), k -> new ArrayList<>()).add(entity);
        }
        return type2Entities;
    }

    private Entity getMainDiseaseEntity(String diseaseName) {
        String key = TYPE_DISEASE + "_" + diseaseName;
        return entityMap.get().get(key);
    }

    private int getIdAsInt(String entityKey) {
        String strId = entityIdMap.get().get(entityKey);
        return Math.abs(strId.hashCode()) % 1000000;
    }

    private List<Entity> removeDuplicateEntities(List<Entity> entities) {
        Map<String, Entity> uniqueEntities = new HashMap<>();
        for (Entity entity : entities) {
            String key = entity.getType() + "_" + entity.getName();
            uniqueEntities.put(key, entity);
        }
        return new ArrayList<>(uniqueEntities.values());
    }

    private List<EntityRelation> removeDuplicateRelations(List<EntityRelation> relations) {
        Map<String, EntityRelation> uniqueRelations = new HashMap<>();
        for (EntityRelation relation : relations) {
            String key = relation.getSourceId() + "_" + relation.getTargetId() + "_" + relation.getRelType();
            uniqueRelations.put(key, relation);
        }
        return new ArrayList<>(uniqueRelations.values());
    }

    private void resetThreadLocal() {
        entityMap.get().clear();
        entityIdMap.get().clear();
        relationList.get().clear();
        relationIdCounter.set(new AtomicInteger(1));
    }

    private void releaseThreadLocal() {
        entityMap.remove();
        entityIdMap.remove();
        relationList.remove();
        relationIdCounter.remove();
    }

    // ========== 结果封装类 ==========
        public record ExtractResult(List<Entity> entityList, List<EntityRelation> relationList) {
    }
}