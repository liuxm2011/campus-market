package com.campusmarket.app.module.ai;

import com.campusmarket.app.module.admin.AiLog;
import com.campusmarket.app.module.admin.AiLogMapper;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;

/**
 * AI 发布助手（AI01~AI03）。
 *
 * <p><b>任何情况不阻断发布</b>（FR-1003）：AI 失败/超时/违禁命中一律降级规则模板，
 * 返回 200 + {@code source=RULE} + {@code fallbackReason}——AI 是建议者不是守门员。
 *
 * <p><b>价格参考不编造</b>（FR-1002 硬要求）：样本 <5 直接 {@code available=false}，
 * 宁可不给也不瞎算——错误的价格锚点会真实影响卖家的定价决策。
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    /** 场景：1图生文 */
    private static final int SCENE_SUGGEST = 1;

    /** 标题上限（与商品域 MAX_TITLE 一致） */
    private static final int MAX_TITLE = 40;
    /** 描述上限：AI 建议不求长，150 字内更易读；超长只截断不丢弃 */
    private static final int MAX_DESCRIPTION = 150;
    /** 描述下限（与商品发布校验 MIN_DESCRIPTION 对齐，低于此值用户提交会被拒） */
    private static final int MIN_DESCRIPTION = 10;
    /** 单图上限：上传主图 ≤5MB，base64 后约 6.7MB，模型侧可接受 */
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private final AiClient aiClient;
    private final AiLogMapper aiLogMapper;
    private final ConfigService configService;
    private final ContentGuard contentGuard;
    private final ObjectMapper objectMapper;
    private final String uploadBaseDir;
    private final String uploadUrlPrefix;

    public AiService(AiClient aiClient, AiLogMapper aiLogMapper, ConfigService configService,
                     ContentGuard contentGuard, ObjectMapper objectMapper,
                     @Value("${cm.upload.base-dir:/data/mk/upload}") String uploadBaseDir,
                     @Value("${cm.upload.url-prefix:/mk/upload/}") String uploadUrlPrefix) {
        this.aiClient = aiClient;
        this.aiLogMapper = aiLogMapper;
        this.configService = configService;
        this.contentGuard = contentGuard;
        this.objectMapper = objectMapper;
        this.uploadBaseDir = uploadBaseDir;
        this.uploadUrlPrefix = uploadUrlPrefix.endsWith("/") ? uploadUrlPrefix : uploadUrlPrefix + "/";
    }

    // ---------------------------------------------------------------- AI01 图生文

    /**
     * 图生文建议。AI 不可用/失败/输出违禁 → 规则模板兜底。
     *
     * <p>图片由前端先上传（U01），这里把 {@code /mk/upload/...} 相对路径还原成本地文件、
     * 转 base64 data URL 给多模态模型**真识图**（模型侧拉外链会超时，见 README 教训 ⑪）。
     * 文件缺失/路径异常时退回纯文本生成，不阻断。
     */
    public AiVO.SuggestResult publishSuggest(Long uid, String imageUrl, Integer categoryId,
                                             String categoryName, String titleDraft,
                                             String condLevel, String deliveryType, String meetPlace) {
        if (!enabled()) {
            // 总开关关闭：AI03 会让前端隐藏入口，但直接调用也要兜住
            return ruleFallback(uid, "AI 功能未开启", categoryId, categoryName);
        }
        int limit = dailyLimit();
        int used = aiLogMapper.countToday(uid, SCENE_SUGGEST, LocalDate.now());
        if (used >= limit) {
            throw new BizException(ErrorCode.AI_DAILY_LIMIT);
        }

        long start = System.currentTimeMillis();
        String fallbackReason = null;
        String title = null;
        String description = null;

        try {
            String system = """
                    你是校园二手交易平台的发布助手。根据商品图片和用户填写的信息生成标题与描述。
                    要求：
                    1. 标题不超过 40 字，包含商品名称 + 用户填写的成色 + 图中可见的关键特征，不使用表情与夸张词；
                    2. 描述 30-150 字：说明用途或来源、成色、图中可见的瑕疵、交付方式；
                    3. 只写图片中能确认的内容和用户提供的信息，不得编造品牌型号、价格、使用时长或瑕疵；
                    4. 严禁出现违禁品（刀具、烟酒、药品、代写代考等）相关内容；
                    5. 只输出 JSON：{"title":"...","description":"..."}，不要输出其它内容。
                    """;
            StringBuilder user = new StringBuilder();
            appendLine(user, "分类", categoryName);
            appendLine(user, "成色", condLevel);
            appendLine(user, "交付方式", deliveryText(deliveryType));
            appendLine(user, "约见地点", meetPlace);
            appendLine(user, "用户草稿", titleDraft);
            user.append("请生成标题与描述。");

            String dataUrl = imageDataUrl(imageUrl);
            String raw = dataUrl != null
                    ? aiClient.chatWithImage(system, user.toString(), dataUrl)
                    : aiClient.chat(system, user.toString());
            JsonNode node = objectMapper.readTree(extractJson(raw));
            // 超长只截断不丢弃：整条降级会让用户拿到一句通用模板，体感比略长的 AI 文案更差
            title = clip(node.path("title").asText("").trim(), MAX_TITLE);
            description = clip(node.path("description").asText("").trim(), MAX_DESCRIPTION);

            if (title.isBlank() || description.length() < MIN_DESCRIPTION) {
                fallbackReason = "AI 返回不完整";
                title = null;
                description = null;
            } else {
                // FR-1005：输出必须过违禁词校验，命中降级
                List<String> dirty = contentGuard.scan(title, description);
                if (!dirty.isEmpty()) {
                    log.info("AI 输出违禁命中，降级模板 uid={} hits={}", uid, dirty.size());
                    fallbackReason = "AI 输出未通过内容校验";
                    title = null;
                    description = null;
                }
            }
        } catch (AiClient.AiException e) {
            log.warn("AI 调用失败，降级模板 uid={} reason={}", uid, e.getMessage());
            fallbackReason = "AI 服务暂不可用";
        } catch (Exception e) {
            log.warn("AI 结果解析失败，降级模板 uid={}", uid, e);
            fallbackReason = "AI 结果解析失败";
        }

        int costMs = (int) (System.currentTimeMillis() - start);
        boolean fallback = title == null;
        writeLog(uid, costMs, !fallback, fallback, fallbackReason);

        if (fallback) {
            String[] tpl = ruleTemplate(categoryName, titleDraft);
            return new AiVO.SuggestResult(tpl[0], tpl[1], categoryId, categoryName,
                    "RULE", fallbackReason, AiVO.DISCLAIMER);
        }
        return new AiVO.SuggestResult(title, description, categoryId, categoryName,
                "AI", null, AiVO.DISCLAIMER);
    }

    // ---------------------------------------------------------------- AI03 额度

    public AiVO.QuotaResult quota(Long uid) {
        boolean on = enabled();
        int limit = dailyLimit();
        int used = on ? aiLogMapper.countToday(uid, SCENE_SUGGEST, LocalDate.now()) : 0;
        return new AiVO.QuotaResult(on, Math.max(0, limit - used), limit);
    }

    // ---------------------------------------------------------------- 内部

    private AiVO.SuggestResult ruleFallback(Long uid, String reason, Integer categoryId, String categoryName) {
        writeLog(uid, 0, false, true, reason);
        String[] tpl = ruleTemplate(categoryName, null);
        return new AiVO.SuggestResult(tpl[0], tpl[1], categoryId, categoryName, "RULE", reason, AiVO.DISCLAIMER);
    }

    /** 规则模板兜底：分类名 + 通用描述 */
    private String[] ruleTemplate(String categoryName, String titleDraft) {
        String cat = categoryName == null || categoryName.isBlank() ? "闲置物品" : categoryName;
        String title = titleDraft == null || titleDraft.isBlank() ? cat + " 二手转让" : titleDraft.trim();
        String description = "自用闲置，成色良好，价格可小刀。请在留言中说明具体瑕疵与交易方式。";
        return new String[]{title, description};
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

    /** 空/空白字段不写进 prompt，避免模型把「空」当成特征去发挥 */
    private static void appendLine(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(label).append("：").append(value.trim()).append("\n");
        }
    }

    private static String deliveryText(String deliveryType) {
        if ("MEET".equalsIgnoreCase(deliveryType)) {
            return "面交";
        }
        if ("EXPRESS".equalsIgnoreCase(deliveryType)) {
            return "快递";
        }
        return null;
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    /**
     * 上传图 → base64 data URL。只认本系统上传前缀（防路径穿越/外链），
     * 读不到则返回 null（调用方退回纯文本生成）。
     */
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
            // 上传服务统一转存 JPEG，这里不必再嗅探格式
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (IOException e) {
            log.warn("AI 帮写读取图片失败 path={}", path, e);
            return null;
        }
    }

    private void writeLog(Long uid, int costMs, boolean success, boolean fallback, String reason) {
        try {
            AiLog aiLog = new AiLog();
            aiLog.setUserId(uid);
            aiLog.setScene(SCENE_SUGGEST);
            aiLog.setModel(aiClient.model());
            aiLog.setCostMs(costMs);
            aiLog.setSuccess(success ? 1 : 0);
            aiLog.setFallback(fallback ? 1 : 0);
            aiLog.setFailReason(reason == null ? "" : reason);
            aiLog.setSendDate(LocalDate.now());
            aiLogMapper.insert(aiLog);
        } catch (Exception e) {
            log.warn("AI 日志写入失败（忽略） uid={}", uid, e);
        }
    }

    private boolean enabled() {
        return configService.getBool("mk.ai.enabled", true);
    }

    private int dailyLimit() {
        return Math.max(1, configService.getInt("mk.ai.daily.limit", 20));
    }
}
