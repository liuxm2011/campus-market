package com.campusmarket.app.module.ai;

import com.campusmarket.app.module.admin.AiLog;
import com.campusmarket.app.module.admin.AiLogMapper;
import com.campusmarket.app.module.market.product.ProductEnums;
import com.campusmarket.app.module.system.category.Category;
import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.support.content.ContentGuard;
import com.campusmarket.common.api.ErrorCode;
import com.campusmarket.common.exception.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * AI 发布助手（AI01 图生结构化闲置建议、AI02 一句话需求结构化解析、AI03 额度）。
 *
 * <p>任何故障/超时一律降级规则兜底，绝不阻断发布。
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private static final int SCENE_SUGGEST = 1;
    private static final int SCENE_WANTED_PARSE = 2;

    private static final String RISK_SAFE = "SAFE";
    private static final String RISK_BLOCK = "BLOCK";
    private static final String DEFAULT_RISK_REASON = "内容疑似包含平台禁售或违规信息，请核对后修改";

    private static final int MAX_TITLE = 40;
    private static final int MAX_DESCRIPTION = 150;
    private static final int MAX_WANTED_DESCRIPTION = 200;
    private static final int MAX_PRICE = 99999;
    private static final BigDecimal MIN_BUDGET = new BigDecimal("0.10");
    private static final BigDecimal MAX_BUDGET = new BigDecimal("99999");
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private static final Pattern SKILL_CATEGORY_PATTERN =
            Pattern.compile("技能|互助|PPT|排版|剪辑|摄影|修图|设计", Pattern.CASE_INSENSITIVE);
    private static final Pattern BUDGET_RANGE_PATTERN =
            Pattern.compile("(\\d+(?:\\.\\d{1,2})?)\\s*[-~～到至]\\s*(\\d+(?:\\.\\d{1,2})?)");
    private static final Pattern BUDGET_MAX_PATTERN =
            Pattern.compile("(?:预算|不超过|最多|封顶|左右)?\\s*(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块|以内|以下|封顶|左右)");

    private final AiClient aiClient;
    private final AiLogMapper aiLogMapper;
    private final CategoryMapper categoryMapper;
    private final ConfigService configService;
    private final ContentGuard contentGuard;
    private final ObjectMapper objectMapper;
    private final String uploadBaseDir;
    private final String uploadUrlPrefix;

    public AiService(AiClient aiClient, AiLogMapper aiLogMapper, CategoryMapper categoryMapper,
                     ConfigService configService, ContentGuard contentGuard, ObjectMapper objectMapper,
                     @Value("${cm.upload.base-dir:/data/mk/upload}") String uploadBaseDir,
                     @Value("${cm.upload.url-prefix:/mk/upload/}") String uploadUrlPrefix) {
        this.aiClient = aiClient;
        this.aiLogMapper = aiLogMapper;
        this.categoryMapper = categoryMapper;
        this.configService = configService;
        this.contentGuard = contentGuard;
        this.objectMapper = objectMapper;
        this.uploadBaseDir = uploadBaseDir;
        this.uploadUrlPrefix = uploadUrlPrefix.endsWith("/") ? uploadUrlPrefix : uploadUrlPrefix + "/";
    }

    static boolean isSkillCategory(String name) {
        return name != null && SKILL_CATEGORY_PATTERN.matcher(name).find();
    }

    public AiVO.SuggestResult publishSuggest(Long uid, String imageUrl, Integer categoryId,
                                             String categoryName, String titleDraft,
                                             String condLevel, String deliveryType, String meetPlace) {
        List<Category> active = activeCategories();
        List<Category> itemCats = filterCategories(active, false);
        Category fallbackCat = resolveCategory(null, categoryId, categoryName, itemCats, active);
        String fallbackCond = resolveCondLevel(null, condLevel, ProductEnums.Cond.LIKE_NEW.name());

        if (!enabled()) {
            writeLog(uid, SCENE_SUGGEST, 0, false, true, "AI 功能未开启");
            return ruleSuggest(fallbackCat, categoryId, categoryName, titleDraft, fallbackCond, "AI 功能未开启");
        }
        checkQuota(uid);

        long start = System.currentTimeMillis();
        String fallbackReason = null;
        AiVO.SuggestResult aiResult = null;

        try {
            String catList = formatCategoryNames(itemCats);
            String system = """
                    你是校园二手交易平台的发布助手。根据图片和用户补充信息，输出严格紧凑的 JSON：
                    {"title":"<=30字","description":"15-80字","categoryName":"从给定分类列表中选一个","condLevel":"NEW|LIKE_NEW|LIGHT_USED|HEAVY_USED","priceMin":整数或null,"priceMax":整数或null,"riskLevel":"SAFE|BLOCK","riskReason":"仅BLOCK时写简短原因"}
                    规则：
                    1. 只写图片可见内容与用户提供的信息，不编造品牌型号或瑕疵，不用表情与夸张词；
                    2. categoryName 必须从给定分类列表中精确选取一个；
                    3. priceMin/priceMax 为校园二手合理参考区间（正整数），拿不准填 null；
                    4. 涉及违禁品（刀具、烟酒、药品、代写代考、刷课等）时 riskLevel="BLOCK" 并给简短 riskReason，否则 "SAFE" 且 riskReason=""；
                    5. 只输出 JSON，不要输出其他任何字符。
                    """;
            StringBuilder user = new StringBuilder();
            appendLine(user, "可选分类列表", catList);
            appendLine(user, "用户已选分类", categoryName);
            appendLine(user, "用户已选成色", condLevel);
            appendLine(user, "交付方式", deliveryText(deliveryType));
            appendLine(user, "约见地点", meetPlace);
            appendLine(user, "用户草稿", titleDraft);
            user.append("请识别并输出结构化建议 JSON。");

            String dataUrl = imageDataUrl(imageUrl);
            String raw = dataUrl != null
                    ? aiClient.chatWithImage(system, user.toString(), dataUrl)
                    : aiClient.chat(system, user.toString());
            JsonNode node = objectMapper.readTree(extractJson(raw));

            String title = clip(node.path("title").asText("").trim(), MAX_TITLE);
            String description = clip(node.path("description").asText("").trim(), MAX_DESCRIPTION);
            Category resolvedCat = resolveCategory(node.path("categoryName").asText(null),
                    categoryId, categoryName, itemCats, active);
            String resolvedCond = resolveCondLevel(node.path("condLevel").asText(null),
                    condLevel, ProductEnums.Cond.LIKE_NEW.name());
            Integer[] priceRange = sanitizePriceRange(node.path("priceMin"), node.path("priceMax"));

            boolean modelBlocked = RISK_BLOCK.equalsIgnoreCase(node.path("riskLevel").asText(""));
            boolean guardBlocked = !scanContent(title, description).isEmpty();
            String riskLevel = (modelBlocked || guardBlocked) ? RISK_BLOCK : RISK_SAFE;
            String riskReason = resolveRiskReason(riskLevel, modelBlocked, node.path("riskReason").asText(null));

            if (title.isBlank() && RISK_SAFE.equals(riskLevel)) {
                fallbackReason = "AI 返回不完整";
            } else {
                Integer outCatId = resolvedCat != null ? resolvedCat.getId() : categoryId;
                String outCatName = resolvedCat != null ? resolvedCat.getName() : categoryName;
                aiResult = new AiVO.SuggestResult(
                        title, description, outCatId, outCatName, resolvedCond,
                        priceRange[0], priceRange[1], riskLevel, riskReason,
                        "AI", null, AiVO.DISCLAIMER);
            }
        } catch (AiClient.AiException e) {
            log.warn("AI 闲置建议调用失败，降级模板 uid={} reason={}", uid, e.getMessage());
            fallbackReason = "AI 服务暂不可用";
        } catch (Exception e) {
            log.warn("AI 闲置建议解析失败，降级模板 uid={}", uid, e);
            fallbackReason = "AI 结果解析失败";
        }

        int costMs = (int) (System.currentTimeMillis() - start);
        boolean fallback = aiResult == null;
        writeLog(uid, SCENE_SUGGEST, costMs, !fallback, fallback, fallbackReason);

        if (fallback) {
            return ruleSuggest(fallbackCat, categoryId, categoryName, titleDraft, fallbackCond, fallbackReason);
        }
        return aiResult;
    }

    public AiVO.WantedParseResult parseWanted(Long uid, String text, String kind) {
        String cleaned = text == null ? "" : text.trim();
        List<Category> active = activeCategories();
        String normalizedKind = normalizeKind(kind);

        if (!enabled()) {
            writeLog(uid, SCENE_WANTED_PARSE, 0, false, true, "AI 功能未开启");
            return ruleWanted(cleaned, normalizedKind, active, "AI 功能未开启");
        }
        checkQuota(uid);

        long start = System.currentTimeMillis();
        String fallbackReason = null;
        AiVO.WantedParseResult aiResult = null;

        try {
            List<Category> scoped = scopedCategories(active, normalizedKind);
            String system = """
                    你是校园闲置与技能互助平台的需求解析助手。将用户一句话需求解析为严格紧凑的 JSON：
                    {"title":"2-40字简洁标题","description":"<=200字补充说明","categoryName":"从给定分类列表中选一个","budgetMin":数字或null,"budgetMax":数字或null,"condLevel":"NEW|LIKE_NEW|LIGHT_USED|HEAVY_USED或null","suggestedKind":"item|skill","riskLevel":"SAFE|BLOCK","riskReason":"仅BLOCK时写简短原因"}
                    规则：
                    1. title 简明概括核心诉求（2-40字）；description 保留时间/成色/要求等细节（<=200字）；
                    2. categoryName 必须从给定分类列表中精确选取一个；
                    3. 用户未提及价格/预算时，budgetMin 和 budgetMax 必须为 null（表示面议）；
                    4. 技能互助需求 suggestedKind="skill" 且 condLevel=null；实物求购 suggestedKind="item"；
                    5. 涉及代写论文、代考、刷课、违禁品（烟酒/刀具/药品等）时 riskLevel="BLOCK" 并给简短 riskReason，否则 "SAFE" 且 riskReason=""；
                    6. 只输出 JSON，不要输出其他任何字符。
                    """;
            StringBuilder user = new StringBuilder();
            appendLine(user, "可选分类列表", formatCategoryNames(scoped));
            appendLine(user, "用户指定类型", normalizedKind);
            appendLine(user, "用户需求原文", cleaned);
            user.append("请解析并输出 JSON。");

            String raw = aiClient.chat(system, user.toString());
            JsonNode node = objectMapper.readTree(extractJson(raw));

            String title = clip(node.path("title").asText("").trim(), MAX_TITLE);
            String description = clip(node.path("description").asText("").trim(), MAX_WANTED_DESCRIPTION);
            String aiKind = normalizeKind(node.path("suggestedKind").asText(null));
            String resolvedKind = aiKind != null ? aiKind : (normalizedKind != null ? normalizedKind : inferKind(cleaned));

            List<Category> kindCats = scopedCategories(active, resolvedKind);
            Category resolvedCat = resolveCategory(node.path("categoryName").asText(null),
                    null, null, kindCats, active);
            if (resolvedCat != null && aiKind == null && normalizedKind == null) {
                resolvedKind = isSkillCategory(resolvedCat.getName()) ? "skill" : "item";
            }

            String[] budget = sanitizeBudgetRange(node.path("budgetMin"), node.path("budgetMax"));
            String resolvedCond = "skill".equals(resolvedKind)
                    ? null
                    : parseCondNameOrNull(node.path("condLevel").asText(null));

            boolean modelBlocked = RISK_BLOCK.equalsIgnoreCase(node.path("riskLevel").asText(""));
            boolean guardBlocked = !scanContent(cleaned, title, description).isEmpty();
            String riskLevel = (modelBlocked || guardBlocked) ? RISK_BLOCK : RISK_SAFE;
            String riskReason = resolveRiskReason(riskLevel, modelBlocked, node.path("riskReason").asText(null));

            if (title.isBlank() && RISK_SAFE.equals(riskLevel)) {
                fallbackReason = "AI 返回不完整";
            } else {
                aiResult = new AiVO.WantedParseResult(
                        title, description,
                        resolvedCat != null ? resolvedCat.getId() : null,
                        resolvedCat != null ? resolvedCat.getName() : null,
                        budget[0], budget[1], resolvedCond, resolvedKind,
                        riskLevel, riskReason, "AI", null);
            }
        } catch (AiClient.AiException e) {
            log.warn("AI 需求解析调用失败，降级规则 uid={} reason={}", uid, e.getMessage());
            fallbackReason = "AI 服务暂不可用";
        } catch (Exception e) {
            log.warn("AI 需求解析失败，降级规则 uid={}", uid, e);
            fallbackReason = "AI 结果解析失败";
        }

        int costMs = (int) (System.currentTimeMillis() - start);
        boolean fallback = aiResult == null;
        writeLog(uid, SCENE_WANTED_PARSE, costMs, !fallback, fallback, fallbackReason);

        if (fallback) {
            return ruleWanted(cleaned, normalizedKind, active, fallbackReason);
        }
        return aiResult;
    }

    // ---------------------------------------------------------------- AI03 额度

    public AiVO.QuotaResult quota(Long uid) {
        boolean on = enabled();
        int limit = dailyLimit();
        int used = on ? usedToday(uid) : 0;
        return new AiVO.QuotaResult(on, Math.max(0, limit - used), limit);
    }

    private AiVO.SuggestResult ruleSuggest(Category cat, Integer fallbackCatId, String fallbackCatName,
                                           String titleDraft, String condLevel, String reason) {
        Integer outCatId = cat != null ? cat.getId() : fallbackCatId;
        String outCatName = cat != null ? cat.getName() : fallbackCatName;
        String displayCat = outCatName == null || outCatName.isBlank() ? "闲置物品" : outCatName;
        String title = titleDraft == null || titleDraft.isBlank()
                ? displayCat + " 闲置转让"
                : clip(titleDraft.trim(), MAX_TITLE);
        String description = "自用闲置，成色良好，校内面交优先，有需要可联系看细节。";
        return new AiVO.SuggestResult(
                title, description, outCatId, outCatName, condLevel,
                null, null, RISK_SAFE, null,
                "RULE", reason, AiVO.DISCLAIMER);
    }

    private AiVO.WantedParseResult ruleWanted(String text, String kind, List<Category> active, String reason) {
        String resolvedKind = kind != null ? kind : inferKind(text);
        List<Category> scoped = scopedCategories(active, resolvedKind);
        Category matched = matchCategoryByKeyword(text, scoped);
        if (matched == null) {
            matched = resolveCategory(null, null, null, scoped, active);
        }

        String title = clip(text.replaceAll("[\\r\\n]+", " ").trim(), MAX_TITLE);
        if (title.length() < 2) {
            title = "skill".equals(resolvedKind) ? "校园技能互助" : "校园闲置求购";
        }
        String description = clip(text, MAX_WANTED_DESCRIPTION);
        String[] budget = extractBudgetFromText(text);

        boolean blocked = !scanContent(text, title, description).isEmpty();
        String riskLevel = blocked ? RISK_BLOCK : RISK_SAFE;
        String riskReason = blocked ? DEFAULT_RISK_REASON : null;

        return new AiVO.WantedParseResult(
                title, description,
                matched != null ? matched.getId() : null,
                matched != null ? matched.getName() : null,
                budget[0], budget[1], null, resolvedKind,
                riskLevel, riskReason, "RULE", reason);
    }

    private void checkQuota(Long uid) {
        int limit = dailyLimit();
        if (usedToday(uid) >= limit) {
            throw new BizException(ErrorCode.AI_DAILY_LIMIT);
        }
    }

    private int usedToday(Long uid) {
        LocalDate today = LocalDate.now();
        return aiLogMapper.countToday(uid, SCENE_SUGGEST, today)
                + aiLogMapper.countToday(uid, SCENE_WANTED_PARSE, today);
    }

    private List<Category> activeCategories() {
        if (categoryMapper == null) {
            return List.of();
        }
        List<Category> list = categoryMapper.selectAllActive();
        return list == null ? List.of() : list;
    }

    private static List<Category> filterCategories(List<Category> all, boolean skill) {
        List<Category> filtered = all.stream()
                .filter(c -> isSkillCategory(c.getName()) == skill)
                .toList();
        return filtered.isEmpty() ? all : filtered;
    }

    private static List<Category> scopedCategories(List<Category> all, String kind) {
        if ("skill".equals(kind)) {
            return filterCategories(all, true);
        }
        if ("item".equals(kind)) {
            return filterCategories(all, false);
        }
        return all;
    }

    private static String formatCategoryNames(List<Category> categories) {
        return categories.stream()
                .map(Category::getName)
                .filter(n -> n != null && !n.isBlank())
                .collect(Collectors.joining("、"));
    }

    private static Category resolveCategory(String aiName, Integer userCatId, String userCatName,
                                            List<Category> preferred, List<Category> all) {
        Category byAi = findCategoryByName(aiName, preferred);
        if (byAi == null) {
            byAi = findCategoryByName(aiName, all);
        }
        if (byAi != null) {
            return byAi;
        }
        if (userCatId != null) {
            for (Category c : all) {
                if (Objects.equals(c.getId(), userCatId)) {
                    return c;
                }
            }
        }
        Category byUserName = findCategoryByName(userCatName, preferred);
        if (byUserName == null) {
            byUserName = findCategoryByName(userCatName, all);
        }
        if (byUserName != null) {
            return byUserName;
        }
        Category other = findCategoryByName("其他", preferred);
        if (other != null) {
            return other;
        }
        if (!preferred.isEmpty()) {
            return preferred.get(0);
        }
        return all.isEmpty() ? null : all.get(0);
    }

    private static Category findCategoryByName(String name, List<Category> categories) {
        if (name == null || name.isBlank() || categories.isEmpty()) {
            return null;
        }
        String target = name.trim();
        for (Category c : categories) {
            if (c.getName() != null && c.getName().trim().equalsIgnoreCase(target)) {
                return c;
            }
        }
        for (Category c : categories) {
            if (c.getName() != null && (c.getName().contains(target) || target.contains(c.getName()))) {
                return c;
            }
        }
        return null;
    }

    private static Category matchCategoryByKeyword(String text, List<Category> categories) {
        if (text == null || text.isBlank() || categories.isEmpty()) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (Category c : categories) {
            if (c.getName() == null || c.getName().isBlank()) {
                continue;
            }
            String catLower = c.getName().trim().toLowerCase(Locale.ROOT);
            if (lower.contains(catLower)) {
                return c;
            }
            for (String token : catLower.split("[/·\\s&与和]+")) {
                if (token.length() >= 2 && lower.contains(token)) {
                    return c;
                }
                if (token.length() >= 4) {
                    for (int i = 0; i + 2 <= token.length(); i += 2) {
                        String chunk = token.substring(i, i + 2);
                        if (lower.contains(chunk)) {
                            return c;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static String resolveCondLevel(String aiCond, String userCond, String defaultCond) {
        String parsedAi = parseCondNameOrNull(aiCond);
        if (parsedAi != null) {
            return parsedAi;
        }
        String parsedUser = parseCondNameOrNull(userCond);
        if (parsedUser != null) {
            return parsedUser;
        }
        return defaultCond;
    }

    private static String parseCondNameOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            ProductEnums.Cond cond = ProductEnums.Cond.parse(raw);
            return cond == null ? null : cond.name();
        } catch (BizException e) {
            return null;
        }
    }

    private static Integer[] sanitizePriceRange(JsonNode minNode, JsonNode maxNode) {
        Integer min = parsePositiveInt(minNode);
        Integer max = parsePositiveInt(maxNode);
        if (min == null && max == null) {
            return new Integer[]{null, null};
        }
        if (min != null && max == null) {
            return new Integer[]{min, min};
        }
        if (min == null) {
            return new Integer[]{null, max};
        }
        if (min > max) {
            return new Integer[]{null, null};
        }
        return new Integer[]{min, max};
    }

    private static Integer parsePositiveInt(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        try {
            int val;
            if (node.isNumber()) {
                val = (int) Math.round(node.asDouble());
            } else {
                String text = node.asText("").trim();
                if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
                    return null;
                }
                val = new BigDecimal(text).setScale(0, RoundingMode.HALF_UP).intValue();
            }
            return (val > 0 && val <= MAX_PRICE) ? val : null;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    private static String[] sanitizeBudgetRange(JsonNode minNode, JsonNode maxNode) {
        BigDecimal min = parseValidBudget(minNode);
        BigDecimal max = parseValidBudget(maxNode);
        if (min == null && max == null) {
            return new String[]{null, null};
        }
        if (min != null && max == null) {
            String v = formatBudget(min);
            return new String[]{v, v};
        }
        if (min == null) {
            return new String[]{null, formatBudget(max)};
        }
        if (min.compareTo(max) > 0) {
            return new String[]{null, null};
        }
        return new String[]{formatBudget(min), formatBudget(max)};
    }

    private static BigDecimal parseValidBudget(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        String text = node.isNumber() ? node.asText() : node.asText("").trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            return null;
        }
        return parseValidBudget(text);
    }

    private static BigDecimal parseValidBudget(String raw) {
        try {
            BigDecimal val = new BigDecimal(raw.trim()).setScale(2, RoundingMode.HALF_UP);
            if (val.compareTo(MIN_BUDGET) < 0 || val.compareTo(MAX_BUDGET) > 0) {
                return null;
            }
            return val;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    private static String formatBudget(BigDecimal val) {
        return val.stripTrailingZeros().toPlainString();
    }

    private static String[] extractBudgetFromText(String text) {
        if (text == null || text.isBlank()) {
            return new String[]{null, null};
        }
        Matcher range = BUDGET_RANGE_PATTERN.matcher(text);
        if (range.find()) {
            BigDecimal min = parseValidBudget(range.group(1));
            BigDecimal max = parseValidBudget(range.group(2));
            if (min != null && max != null && min.compareTo(max) <= 0) {
                return new String[]{formatBudget(min), formatBudget(max)};
            }
        }
        Matcher single = BUDGET_MAX_PATTERN.matcher(text);
        if (single.find()) {
            BigDecimal max = parseValidBudget(single.group(1));
            if (max != null) {
                return new String[]{null, formatBudget(max)};
            }
        }
        return new String[]{null, null};
    }

    private static String normalizeKind(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if ("skill".equals(trimmed) || "item".equals(trimmed)) {
            return trimmed;
        }
        return null;
    }

    private static String inferKind(String text) {
        return isSkillCategory(text) ? "skill" : "item";
    }

    private List<String> scanContent(String... texts) {
        if (contentGuard == null) {
            return List.of();
        }
        List<String> hits = contentGuard.scan(texts);
        return hits == null ? List.of() : hits;
    }

    private String resolveRiskReason(String riskLevel, boolean modelBlocked, String rawModelReason) {
        if (!RISK_BLOCK.equals(riskLevel)) {
            return null;
        }
        if (modelBlocked && rawModelReason != null && !rawModelReason.isBlank()
                && scanContent(rawModelReason).isEmpty()) {
            return clip(rawModelReason.trim(), 60);
        }
        return DEFAULT_RISK_REASON;
    }

    /** 模型可能包一层 ```json 围栏，剥掉 */
    private String extractJson(String raw) {
        String s = raw.trim();
        if (s.startsWith("```")) {
            int first = s.indexOf('\n');
            int last = s.lastIndexOf("```");
            if (first > 0 && last > first) {
                s = s.substring(first + 1, last).trim();
            }
        }
        return s;
    }

    private static void appendLine(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(label).append("：").append(value.trim()).append("\n");
        }
    }

    private static String deliveryText(String deliveryType) {
        if ("MEET".equalsIgnoreCase(deliveryType)) {
            return "面交";
        }
        if ("PICKUP".equalsIgnoreCase(deliveryType)) {
            return "校内自提";
        }
        if ("EXPRESS".equalsIgnoreCase(deliveryType)) {
            return "快递";
        }
        return null;
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private String imageDataUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank() || !imageUrl.startsWith(uploadUrlPrefix)) {
            return null;
        }
        String relative = imageUrl.substring(uploadUrlPrefix.length());
        if (relative.isBlank() || relative.contains("..")) {
            return null;
        }
        Path base = Paths.get(uploadBaseDir).toAbsolutePath().normalize();
        Path path = base.resolve(relative).normalize();
        if (!path.startsWith(base)) {
            return null;
        }
        try {
            if (!Files.isRegularFile(path)) {
                return null;
            }
            long size = Files.size(path);
            if (size <= 0 || size > MAX_IMAGE_BYTES) {
                return null;
            }
            String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
            String mime = lower.endsWith(".webp") ? "image/webp"
                    : lower.endsWith(".png") ? "image/png"
                    : "image/jpeg";
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (IOException e) {
            log.warn("AI 帮写读取图片失败 path={}", path, e);
            return null;
        }
    }

    private void writeLog(Long uid, int scene, int costMs, boolean success, boolean fallback, String reason) {
        try {
            AiLog aiLog = new AiLog();
            aiLog.setUserId(uid);
            aiLog.setScene(scene);
            aiLog.setModel(aiClient.model());
            aiLog.setCostMs(costMs);
            aiLog.setSuccess(success ? 1 : 0);
            aiLog.setFallback(fallback ? 1 : 0);
            aiLog.setFailReason(reason == null ? "" : reason);
            aiLog.setSendDate(LocalDate.now());
            aiLogMapper.insert(aiLog);
        } catch (Exception e) {
            log.warn("AI 日志写入失败（忽略） uid={} scene={}", uid, scene, e);
        }
    }

    private boolean enabled() {
        return configService.getBool("mk.ai.enabled", true);
    }

    private int dailyLimit() {
        return Math.max(1, configService.getInt("mk.ai.daily.limit", 20));
    }
}
