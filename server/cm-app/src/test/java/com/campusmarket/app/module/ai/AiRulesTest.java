package com.campusmarket.app.module.ai;

import com.campusmarket.app.module.admin.AiLog;
import com.campusmarket.app.module.admin.AiLogMapper;
import com.campusmarket.app.module.system.category.Category;
import com.campusmarket.app.module.system.category.CategoryMapper;
import com.campusmarket.app.module.system.config.ConfigService;
import com.campusmarket.app.support.content.ContentGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiRulesTest {

    private static final Long UID = 10L;

    @TempDir
    Path uploadDir;

    private AiClient aiClient;
    private AiLogMapper aiLogMapper;
    private CategoryMapper categoryMapper;
    private ConfigService configService;
    private ContentGuard contentGuard;
    private AiService service;

    @BeforeEach
    void setUp() throws Exception {
        Files.write(uploadDir.resolve("a.jpg"), new byte[]{1, 2, 3});
        aiClient = mock(AiClient.class);
        aiLogMapper = mock(AiLogMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        configService = mock(ConfigService.class);
        contentGuard = mock(ContentGuard.class);

        when(aiClient.model()).thenReturn("doubao-seed-2.0-mini");
        when(configService.getBool(anyString(), anyBoolean())).thenReturn(true);
        when(configService.getInt(anyString(), anyInt())).thenReturn(20);
        when(aiLogMapper.countToday(anyLong(), anyInt(), any())).thenReturn(0);
        when(contentGuard.scan(any(String[].class))).thenReturn(List.of());
        when(categoryMapper.selectAllActive()).thenReturn(List.of(
                cat(1, "教材图书"),
                cat(2, "数码电子"),
                cat(3, "其他"),
                cat(10, "PPT排版与设计"),
                cat(11, "摄影修图技能")
        ));

        service = new AiService(aiClient, aiLogMapper, categoryMapper, configService,
                contentGuard, new ObjectMapper(), uploadDir.toString(), "/mk/upload/");
    }

    private static Category cat(int id, String name) {
        Category c = new Category();
        c.setId(id);
        c.setName(name);
        return c;
    }

    private String extract(String raw) throws Exception {
        Method m = AiService.class.getDeclaredMethod("extractJson", String.class);
        m.setAccessible(true);
        return (String) m.invoke(service, raw);
    }

    @Test
    @DisplayName("模型输出带 ```json 围栏时剥离，裸 JSON 原样返回")
    void extractJsonFence() throws Exception {
        assertEquals("{\"title\":\"a\"}", extract("{\"title\":\"a\"}"));
        assertEquals("{\"title\":\"a\"}", extract("  {\"title\":\"a\"}  "));
        assertEquals("{\"title\":\"a\"}", extract("```json\n{\"title\":\"a\"}\n```"));
        assertEquals("{\"title\":\"a\"}", extract("```\n{\"title\":\"a\"}\n```"));
    }

    @Test
    @DisplayName("publishSuggest 正常返回结构化字段：分类、成色、价格区间与 SAFE")
    void publishSuggestStructuredFields() {
        when(aiClient.chatWithImage(anyString(), anyString(), anyString())).thenReturn("""
                ```json
                {"isItem":true,"title":"九成新索尼降噪耳机","description":"自用半年，功能完好无磕碰，附充电线。","categoryName":"数码电子","condLevel":"LIKE_NEW","priceMin":600,"priceMax":750,"riskLevel":"SAFE","riskReason":""}
                ```""");

        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/a.jpg",
                null, null, null, null, "MEET", "图书馆");

        assertEquals("AI", res.source());
        assertTrue(res.recognized());
        assertEquals("九成新索尼降噪耳机", res.title());
        assertEquals(2, res.categoryId());
        assertEquals("数码电子", res.categoryName());
        assertEquals("LIKE_NEW", res.condLevel());
        assertEquals(600, res.priceMin());
        assertEquals(750, res.priceMax());
        assertEquals("SAFE", res.riskLevel());
        assertNull(res.riskReason());
        assertNull(res.fallbackReason());
        verify(aiLogMapper).insert(any(AiLog.class));
    }

    @Test
    @DisplayName("publishSuggest 命中 ContentGuard 时返回 BLOCK 且不回显敏感词")
    void publishSuggestRiskBlockDoesNotEchoSensitiveWords() {
        when(aiClient.chatWithImage(anyString(), anyString(), anyString())).thenReturn("""
                {"isItem":true,"title":"代写毕业论文","description":"专业代写","categoryName":"其他","condLevel":"NEW","priceMin":200,"priceMax":500,"riskLevel":"SAFE","riskReason":""}
                """);
        when(contentGuard.scan(any(String[].class))).thenReturn(List.of("代写论文"));

        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/a.jpg",
                null, null, null, null, null, null);

        assertEquals("AI", res.source());
        assertEquals("BLOCK", res.riskLevel());
        assertNotNull(res.riskReason());
        assertFalse(res.riskReason().contains("代写论文"));
    }

    @Test
    @DisplayName("publishSuggest 调用异常时降级 RULE：不预填任何内容，recognized=false，不阻断发布")
    void publishSuggestFallbackToRule() {
        when(aiClient.chatWithImage(anyString(), anyString(), anyString()))
                .thenThrow(new AiClient.AiException("timeout"));

        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/a.jpg",
                null, null, "二手台灯", null, null, null);

        assertEquals("RULE", res.source());
        assertFalse(res.recognized());
        assertEquals("SAFE", res.riskLevel());
        assertNull(res.title());
        assertNull(res.description());
        assertNull(res.categoryId());
        assertNull(res.condLevel());
        assertNull(res.priceMin());
        assertNotNull(res.fallbackReason());
    }

    @Test
    @DisplayName("publishSuggest 截图等非商品图：recognized=false 且不预填，仍记一次成功调用")
    void publishSuggestNotAnItem() {
        when(aiClient.chatWithImage(anyString(), anyString(), anyString())).thenReturn("""
                {"isItem":false,"title":null,"description":null,"categoryName":null,"condLevel":null,"priceMin":null,"priceMax":null,"riskLevel":"SAFE","riskReason":""}
                """);

        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/a.jpg",
                2, "数码电子", "手写草稿标题", "LIKE_NEW", null, null);

        assertEquals("AI", res.source());
        assertFalse(res.recognized());
        assertNull(res.title());
        assertNull(res.description());
        assertNull(res.categoryId());
        assertNull(res.priceMin());
        assertEquals("SAFE", res.riskLevel());
        assertNotNull(res.fallbackReason());
        verify(aiLogMapper).insert(any(AiLog.class));
    }

    @Test
    @DisplayName("publishSuggest 图片读不到时不调模型、不编造内容、不消耗额度")
    void publishSuggestUnreadableImageSkipsModel() {
        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/missing.jpg",
                null, null, null, null, null, null);

        assertEquals("RULE", res.source());
        assertFalse(res.recognized());
        assertNull(res.title());
        verify(aiClient, never()).chatWithImage(anyString(), anyString(), anyString());
        verify(aiLogMapper, never()).insert(any(AiLog.class));
    }

    @Test
    @DisplayName("publishSuggest AI 总开关关闭时 recognized=false，不调模型")
    void publishSuggestDisabled() {
        when(configService.getBool(anyString(), anyBoolean())).thenReturn(false);

        AiVO.SuggestResult res = service.publishSuggest(UID, "/mk/upload/a.jpg",
                null, null, null, null, null, null);

        assertEquals("RULE", res.source());
        assertFalse(res.recognized());
        verify(aiClient, never()).chatWithImage(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("parseWanted 正常解析实物求购：分类、预算、成色与 suggestedKind")
    void parseWantedAiItem() {
        when(aiClient.chat(anyString(), anyString())).thenReturn("""
                {"title":"求购高数第七版教材","description":"带课后习题答案最好，校内面交","categoryName":"教材图书","budgetMin":15,"budgetMax":30,"condLevel":"LIGHT_USED","suggestedKind":"item","riskLevel":"SAFE","riskReason":""}
                """);

        AiVO.WantedParseResult res = service.parseWanted(UID, "收一本高数第七版，预算15-30", null);

        assertEquals("AI", res.source());
        assertEquals("求购高数第七版教材", res.title());
        assertEquals(1, res.categoryId());
        assertEquals("教材图书", res.categoryName());
        assertEquals("15", res.budgetMin());
        assertEquals("30", res.budgetMax());
        assertEquals("LIGHT_USED", res.condLevel());
        assertEquals("item", res.suggestedKind());
        assertEquals("SAFE", res.riskLevel());
    }

    @Test
    @DisplayName("parseWanted 技能互助强制 condLevel=null，未提价格时预算为 null")
    void parseWantedAiSkillClearsCondAndBudget() {
        when(aiClient.chat(anyString(), anyString())).thenReturn("""
                {"title":"求帮忙美化答辩PPT","description":"约20页，周六前完成","categoryName":"PPT排版与设计","budgetMin":null,"budgetMax":null,"condLevel":"NEW","suggestedKind":"skill","riskLevel":"SAFE","riskReason":""}
                """);

        AiVO.WantedParseResult res = service.parseWanted(UID, "求同学帮忙美化答辩PPT，周六前交", "skill");

        assertEquals("AI", res.source());
        assertEquals(10, res.categoryId());
        assertEquals("skill", res.suggestedKind());
        assertNull(res.condLevel());
        assertNull(res.budgetMin());
        assertNull(res.budgetMax());
    }

    @Test
    @DisplayName("parseWanted 降级 RULE：正则提取预算、关键词匹配分类、命中违禁词标记 BLOCK")
    void parseWantedRuleFallback() {
        when(aiClient.chat(anyString(), anyString())).thenThrow(new AiClient.AiException("network error"));

        AiVO.WantedParseResult r1 = service.parseWanted(UID, "想收一台数码相机，100-200元", null);
        assertEquals("RULE", r1.source());
        assertEquals("item", r1.suggestedKind());
        assertEquals(2, r1.categoryId());
        assertEquals("100", r1.budgetMin());
        assertEquals("200", r1.budgetMax());
        assertEquals("SAFE", r1.riskLevel());

        AiVO.WantedParseResult r2 = service.parseWanted(UID, "求帮忙做PPT排版，50以内", null);
        assertEquals("RULE", r2.source());
        assertEquals("skill", r2.suggestedKind());
        assertEquals(10, r2.categoryId());
        assertNull(r2.budgetMin());
        assertEquals("50", r2.budgetMax());

        when(contentGuard.scan(any(String[].class))).thenReturn(List.of("代考"));
        AiVO.WantedParseResult r3 = service.parseWanted(UID, "找人代考英语四级", null);
        assertEquals("RULE", r3.source());
        assertEquals("BLOCK", r3.riskLevel());
        assertNotNull(r3.riskReason());
        assertFalse(r3.riskReason().contains("代考"));
    }
}
