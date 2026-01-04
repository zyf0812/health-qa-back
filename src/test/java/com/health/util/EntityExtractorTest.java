package com.health.util;

import com.health.domain.Entity;
import com.health.domain.EntityRelation;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 6类医疗实体提取测试类（平衡版）
 * 核心特性：
 * 1. 适度严格过滤，不遗漏有效医疗信息
 * 2. 规范的单元测试结构，完善的异常处理
 * 3. 清晰的结构化输出，便于结果验证
 * 4. 统计汇总能力，直观展示提取效果
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = com.health.demo.DemoApplication.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class) // 按顺序执行测试
public class EntityExtractorTest {

    // 平衡版校验规则
    private static final Pattern VALID_NAME_PATTERN = Pattern.compile("^[\\u4e00-\\u9fa5a-zA-Z0-9]+$");
    private static final int MIN_NAME_LEN = 2;
    private static final int MAX_NAME_LEN = 15;
    private static final Set<String> INVALID_WORDS = new HashSet<>(Arrays.asList("广告", "推广", "点击", "查看", "更多", "加载失败"));
    // 有效提取标签（扩展覆盖更多医疗维度）
    private static final List<String> VALID_EXTRACT_TAGS = Arrays.asList(
            "疾病名", "简介", "症状", "常见症状", "典型症状", "主要症状",
            "宜吃食材", "推荐食材", "食疗食谱", "推荐食谱", "治疗方法", "西医治疗",
            "中医治疗", "禁忌食材", "禁忌行为", "忌吃食材", "临床表现", "体征"
    );
    // 实体类型顺序（统一输出展示）
    private static final List<String> ENTITY_TYPE_ORDER = Arrays.asList(
            UniversalEntityExtractor.TYPE_DISEASE,
            UniversalEntityExtractor.TYPE_SYMPTOM,
            UniversalEntityExtractor.TYPE_FOOD,
            UniversalEntityExtractor.TYPE_RECIPE,
            UniversalEntityExtractor.TYPE_TREATMENT,
            UniversalEntityExtractor.TYPE_FORBIDDEN
    );
    // ========== 配置常量（统一管理） ==========
    @Autowired
    private HealthCrawler healthCrawler;
    @Autowired
    private UniversalEntityExtractor entityExtractor;
    // 统计变量（汇总测试结果）
    private int totalDiseaseCount = 0;
    private int validDiseaseCount = 0;
    private final Map<String, Integer> entityTypeCount = new HashMap<>();
    private int totalRelationCount = 0;

    // ========== 测试前置/后置处理 ==========
    @BeforeEach
    void setUp() {
        // 初始化统计变量
        totalDiseaseCount = 0;
        validDiseaseCount = 0;
        entityTypeCount.clear();
        totalRelationCount = 0;
        // 初始化实体类型计数
        ENTITY_TYPE_ORDER.forEach(type -> entityTypeCount.put(type, 0));

        System.out.println("\n========================================");
        System.out.println("========== 测试前置准备完成 ==========");
        System.out.println("========================================");
    }

    @AfterEach
    void tearDown() {
        // 输出测试汇总统计
        printTestSummary();
        System.out.println("\n========================================");
        System.out.println("========== 测试后置清理完成 ==========");
        System.out.println("========================================");
    }

    // ========== 核心测试方法 ==========
    @Test
    @Order(1) // 标记执行顺序
    @DisplayName("平衡版医疗实体提取测试（含统计汇总）")
    void testExtractAndPrintToConsole() {
        // 1. 爬取数据（增加超时/空值防护）
        System.out.println("\n📌 开始爬取疾病数据...");
        List<Map<String, String>> crawlerMapList = healthCrawler.crawlDxyColdData();

        // 空值校验（严格断言）
        Assertions.assertNotNull(crawlerMapList, "爬虫返回数据不能为空");
        totalDiseaseCount = crawlerMapList.size();

        if (crawlerMapList.isEmpty()) {
            System.out.println("❌ 爬虫未获取到任何疾病数据！");
            return;
        }
        System.out.printf("✅ 爬虫成功获取 %d 条疾病数据\n\n", totalDiseaseCount);

        // 2. 遍历处理（平衡版过滤+结构化提取）
        for (int i = 0; i < crawlerMapList.size(); i++) {
            Map<String, String> diseaseMap = crawlerMapList.get(i);
            String diseaseName = Optional.ofNullable(diseaseMap.get("疾病名"))
                    .map(String::trim)
                    .orElse("未知疾病");

            // 过滤无效疾病名（增强版）
            if (isInvalidDiseaseName(diseaseName)) {
                log.warn("【第 {} 条】跳过无效疾病名：{}", i + 1, diseaseName);
                System.out.printf("【第 %d 条】跳过无效疾病名：%s\n", i + 1, diseaseName);
                continue;
            }

            // 构建平衡版提取文本（优化清理逻辑）
            String extractText = buildBalanceExtractText(diseaseMap);
            if (extractText.isEmpty()) {
                log.warn("【第 {} 条】疾病 {} 无有效提取文本，跳过", i + 1, diseaseName);
                System.out.printf("【第 %d 条】疾病 %s 无有效提取文本，跳过\n", i + 1, diseaseName);
                continue;
            }

            // 提取实体和关系（增加异常捕获）
            UniversalEntityExtractor.ExtractResult result;
            try {
                result = entityExtractor.extract(extractText, diseaseName);
            } catch (Exception e) {
                log.error("【第 {} 条】疾病 {} 提取失败：{}", i + 1, diseaseName, e.getMessage(), e);
                System.out.printf("【第 %d 条】疾病 %s 提取失败：%s\n", i + 1, diseaseName, e.getMessage());
                continue;
            }

            // 过滤有效实体（平衡版规则）
            List<Entity> validEntities = filterValidEntities(result.entityList());
            List<EntityRelation> validRelations = filterValidRelations(result.relationList(), validEntities);

            // 更新统计
            validDiseaseCount++;
            updateEntityCount(validEntities);
            totalRelationCount += validRelations.size();

            // 结构化输出结果
            printBalanceResult(i + 1, diseaseName, validEntities, validRelations);
        }
    }

    // ========== 核心辅助方法（优化版） ==========

    /**
     * 校验是否为无效疾病名（增强版规则）
     */
    private boolean isInvalidDiseaseName(String diseaseName) {
        return "未知疾病".equals(diseaseName)
                || diseaseName.length() < MIN_NAME_LEN
                || diseaseName.length() > MAX_NAME_LEN
                || INVALID_WORDS.stream().anyMatch(diseaseName::contains)
                || !VALID_NAME_PATTERN.matcher(diseaseName).matches();
    }

    /**
     * 构建平衡版提取文本（优化清理逻辑）
     */
    private String buildBalanceExtractText(Map<String, String> diseaseMap) {
        StringBuilder sb = new StringBuilder();

        for (String tag : VALID_EXTRACT_TAGS) {
            String content = Optional.ofNullable(diseaseMap.get(tag)).orElse("").trim();
            if (content.isEmpty() || "无相关文本内容".equals(content)) {
                continue;
            }

            // 智能清理无效内容（保留医疗语义）
            String cleanContent = cleanInvalidContent(content);
            if (cleanContent.isEmpty()) {
                continue;
            }

            sb.append(tag).append("：").append(cleanContent).append("\n");
        }

        return sb.toString().trim();
    }

    /**
     * 清理无效内容（保留医疗核心语义）
     */
    private String cleanInvalidContent(String content) {
        // 1. 移除无效关键词
        String cleanContent = content;
        for (String invalid : INVALID_WORDS) {
            cleanContent = cleanContent.replace(invalid, "");
        }
        // 2. 移除特殊符号（保留中文标点）
        cleanContent = cleanContent.replaceAll("[\\p{ASCII}&&[^,，。！？；:：]]", "");
        // 3. 合并连续空白
        cleanContent = cleanContent.replaceAll("\\s+", " ").trim();

        return cleanContent;
    }

    /**
     * 过滤有效实体（平衡版规则）
     */
    private List<Entity> filterValidEntities(List<Entity> entityList) {
        if (entityList == null || entityList.isEmpty()) {
            return Collections.emptyList();
        }

        return entityList.stream()
                .filter(entity -> {
                    String name = entity.getName().trim();
                    // 过滤规则：长度合法 + 匹配正则 + 不含无效词
                    return name.length() >= MIN_NAME_LEN
                            && name.length() <= MAX_NAME_LEN
                            && VALID_NAME_PATTERN.matcher(name).matches()
                            && !INVALID_WORDS.stream().anyMatch(name::contains);
                })
                .collect(Collectors.toList());
    }

    /**
     * 过滤有效关系（关联有效实体）
     */
    private List<EntityRelation> filterValidRelations(List<EntityRelation> relationList, List<Entity> validEntities) {
        if (relationList == null || relationList.isEmpty() || validEntities.isEmpty()) {
            return Collections.emptyList();
        }

        // 构建有效实体ID映射
        Set<Integer> validEntityIds = validEntities.stream()
                .map(entity -> Math.abs(entity.getId().hashCode()) % 1000000)
                .collect(Collectors.toSet());

        // 仅保留关联有效实体的关系
        return relationList.stream()
                .filter(relation -> validEntityIds.contains(relation.getSourceId())
                        && validEntityIds.contains(relation.getTargetId()))
                .collect(Collectors.toList());
    }

    /**
     * 结构化输出平衡版结果（优化展示体验）
     */
    private void printBalanceResult(int index, String diseaseName, List<Entity> entityList, List<EntityRelation> relationList) {
        // 按类型分组实体（按指定顺序）
        Map<String, List<Entity>> type2Entities = groupEntitiesByType(entityList);

        // 输出标题（美化格式）
        System.out.println("========================================");
        System.out.printf("========== 第 %d 条：%s（平衡版提取） ==========\n", index, diseaseName);
        System.out.println("========================================");

        // 输出6类实体（按固定顺序）
        System.out.println("\n📋 【6类实体列表（适度严格过滤）】");
        System.out.println("----------------------------------------");
        for (String type : ENTITY_TYPE_ORDER) {
            List<Entity> entities = type2Entities.getOrDefault(type, Collections.emptyList());
            System.out.printf("🔹 %s（共%d个）：\n", type, entities.size());

            if (entities.isEmpty()) {
                System.out.println("   └── 无相关实体");
                continue;
            }

            for (int i = 0; i < entities.size(); i++) {
                Entity e = entities.get(i);
                System.out.printf("   └── %d. 名称：%s | 描述：%s\n",
                        i + 1, e.getName(), e.getDesc().replaceAll("【.*?】", ""));
            }
        }

        // 输出实体关系（优化展示）
        System.out.println("\n🔗 【实体关系列表（医疗逻辑精准）】");
        System.out.println("----------------------------------------");
        if (relationList.isEmpty()) {
            System.out.println("❌ 未提取到有效医疗关系");
        } else {
            System.out.printf("✅ 共提取到 %d 条有效关系：\n", relationList.size());
            for (int i = 0; i < relationList.size(); i++) {
                EntityRelation r = relationList.get(i);
                String sourceName = getEntityNameById(entityList, r.getSourceId());
                String targetName = getEntityNameById(entityList, r.getTargetId());
                System.out.printf("   %d. %s --[%s]--> %s\n",
                        i + 1, sourceName, r.getRelType(), targetName);
            }
        }
        System.out.println("\n========================================\n");
    }

    // ========== 辅助方法（优化重构） ==========

    /**
     * 按类型分组实体（优化性能）
     */
    private Map<String, List<Entity>> groupEntitiesByType(List<Entity> entityList) {
        Map<String, List<Entity>> type2Entities = new LinkedHashMap<>();
        // 初始化所有类型，保证顺序
        ENTITY_TYPE_ORDER.forEach(type -> type2Entities.put(type, new ArrayList<>()));

        for (Entity entity : entityList) {
            String type = entity.getType();
            if (type2Entities.containsKey(type)) {
                type2Entities.get(type).add(entity);
            } else {
                // 兼容未定义的实体类型
                type2Entities.computeIfAbsent(type, k -> new ArrayList<>()).add(entity);
            }
        }
        return type2Entities;
    }

    /**
     * 根据ID查找实体名称（优化查找效率）
     */
    private String getEntityNameById(List<Entity> entityList, Integer entityId) {
        // 构建ID-名称映射（避免多次遍历）
        Map<Integer, String> idToName = entityList.stream()
                .collect(Collectors.toMap(
                        e -> Math.abs(e.getId().hashCode()) % 1000000,
                        Entity::getName,
                        (existing, replacement) -> existing // 去重保留第一个
                ));

        return idToName.getOrDefault(entityId, "未知实体");
    }

    /**
     * 更新实体计数统计
     */
    private void updateEntityCount(List<Entity> validEntities) {
        for (Entity entity : validEntities) {
            String type = entity.getType();
            entityTypeCount.put(type, entityTypeCount.getOrDefault(type, 0) + 1);
        }
    }

    /**
     * 输出测试汇总统计（核心优化）
     */
    private void printTestSummary() {
        System.out.println("\n========================================");
        System.out.println("========== 测试结果汇总（平衡版） ==========");
        System.out.println("========================================");
        System.out.printf("📊 总爬取疾病数：%d\n", totalDiseaseCount);
        System.out.printf("✅ 有效疾病数（可提取）：%d\n", validDiseaseCount);
        System.out.printf("❌ 无效/跳过疾病数：%d\n", totalDiseaseCount - validDiseaseCount);
        System.out.printf("🔗 总有效关系数：%d\n", totalRelationCount);

        System.out.println("\n📈 各类型实体提取统计：");
        System.out.println("----------------------------------------");
        for (String type : ENTITY_TYPE_ORDER) {
            int count = entityTypeCount.getOrDefault(type, 0);
            System.out.printf("🔹 %s：%d 个\n", type, count);
        }

        // 计算总体提取率
        int totalEntityCount = entityTypeCount.values().stream().mapToInt(Integer::intValue).sum();
        double avgEntityPerDisease = validDiseaseCount > 0 ? (double) totalEntityCount / validDiseaseCount : 0;
        double avgRelationPerDisease = validDiseaseCount > 0 ? (double) totalRelationCount / validDiseaseCount : 0;

        System.out.println("\n📉 提取效率统计：");
        System.out.println("----------------------------------------");
        System.out.printf("✅ 实体总数：%d\n", totalEntityCount);
        System.out.printf("📊 单疾病平均实体数：%.2f\n", avgEntityPerDisease);
        System.out.printf("📊 单疾病平均关系数：%.2f\n", avgRelationPerDisease);
        System.out.println("========================================");
    }
}