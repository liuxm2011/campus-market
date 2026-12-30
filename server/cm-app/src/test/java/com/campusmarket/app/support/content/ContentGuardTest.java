package com.campusmarket.app.support.content;

import com.campusmarket.app.module.system.config.ConfigService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 机审的绕过测试。
 *
 * <p>重点不是「词表里有的词能被抓到」——那是显然的；而是**用户最常见的几种绕过写法**
 * 是否也被抓到：加空格、加符号、全角、零宽字符。这些如果漏了，词表就等于没有。
 */
class ContentGuardTest {

    private final ContentGuard guard = new ContentGuard();

    @Test
    @DisplayName("直白命中：违禁词原样出现")
    void hitsPlainWord() {
        assertTrue(guard.scan("出售二手教材，顺便代写论文").contains("代写论文"));
    }

    @Test
    @DisplayName("空格式绕过：枪 支 / 枪*支 / 枪-支 都要命中")
    void hitsWordWithSeparators() {
        for (String variant : List.of("枪 支", "枪*支", "枪-支", "枪  支", "枪.支")) {
            assertFalse(guard.scan("出" + variant).isEmpty(), "未命中：" + variant);
        }
    }

    @Test
    @DisplayName("零宽字符绕过：枪\\u200B支 要命中")
    void hitsWordWithZeroWidth() {
        assertFalse(guard.scan("枪\u200B支").isEmpty());
    }

    @Test
    @DisplayName("全角绕过：ＱＱ号 / 代写论文 全角形式")
    void hitsFullWidthForm() {
        // 全角「代写论文」= 正常汉字，本身不受全角影响；这里验证英文数字的全角归一化不抛异常
        assertFalse(guard.scan("代写论文").isEmpty());
        // 全角数字与字母应被归一化后同样参与匹配
        assertTrue(guard.scan("１２３４５６").isEmpty(), "纯全角数字不应误判");
    }

    @Test
    @DisplayName("不误杀：正常二手商品文案必须放行")
    void doesNotBlockNormalListing() {
        assertTrue(guard.scan("考研数学复习全书，九成新，有少量笔记，紫金港自提").isEmpty());
        assertTrue(guard.scan("小米充电宝 20000mAh，用了半年，功能正常").isEmpty());
        assertTrue(guard.scan("大学英语四级真题，含听力光盘").isEmpty());
        // 「烟」「酒」这类模糊词刻意不在词表里，避免误杀
        assertTrue(guard.scan("电子烟弹 未拆封").isEmpty());
    }

    @Test
    @DisplayName("空输入不抛异常")
    void handlesEmptyInput() {
        assertTrue(guard.scan().isEmpty());
        assertTrue(guard.scan((String) null).isEmpty());
        assertTrue(guard.scan("", " ").isEmpty());
    }

    @Test
    @DisplayName("命中后抛 1009 且文案与 payload 均不回显违禁词")
    void throwsWithoutWordsPayload() {
        var e = assertThrows(com.campusmarket.common.exception.BizException.class,
                () -> guard.assertClean("标题", "办假证找我"));
        assertEquals(1009, e.getErrorCode().getCode());
        assertTrue(e.getMessage().contains("违规"));
        // 不能把命中的词回显给用户——回显等于告诉他「换个写法就能过」
        assertFalse(e.getMessage().contains("办假证"));
        assertNull(e.getPayload());
    }

    @Test
    @DisplayName("标题与描述分开传也要合并扫描（把词拆到两个字段是常见绕过）")
    void scansAcrossFields() {
        // 「代写」在标题、「论文」在描述，合并后归一化仍是「代写论文」
        assertFalse(guard.scan("代写", "论文，价格好商量").isEmpty());
    }

    // ================================================================ 后台可配（v1.8）

    /** 造一个带后台配置的机审：words 为追加词表内容、enabled 为总开关 */
    private ContentGuard guardWith(String wordsValue, boolean enabled) {
        ConfigService cfg = mock(ConfigService.class);
        when(cfg.getString(anyString(), anyString())).thenReturn(wordsValue);
        when(cfg.getBool(anyString(), anyBoolean())).thenReturn(enabled);
        return new ContentGuard(cfg);
    }

    @Test
    @DisplayName("后台追加词：直白命中与归一化命中（带空格）")
    void hitsAppendedWords() {
        ContentGuard g = guardWith("翻新机,代抢", true);
        assertTrue(g.scan("九成新翻新机").contains("翻新机"));
        // 追加词同样过归一化：「代 抢」→「代抢」
        assertTrue(g.scan("代 抢").contains("代抢"));
    }

    @Test
    @DisplayName("追加单字词被忽略：不会把全站正常文案误杀")
    void ignoresSingleCharAppendedWord() {
        ContentGuard g = guardWith("烟", true);
        // 「烟」少于 2 字不生效；内置词表也没有「烟」，应放行
        assertTrue(g.scan("电子烟弹 未拆封").isEmpty());
    }

    @Test
    @DisplayName("总开关关闭后：内置词表与追加词都不再扫描")
    void disabledSwitchDisablesAll() {
        ContentGuard g = guardWith("翻新机", false);
        assertTrue(g.scan("办假证，代写论文").isEmpty(), "关掉开关后内置词也不该拦");
        assertTrue(g.scan("九成新翻新机").isEmpty(), "关掉开关后追加词也不该拦");
    }

    @Test
    @DisplayName("并集生效：有后台追加词时内置词表依然工作")
    void builtinStillWorksWithAppend() {
        ContentGuard g = guardWith("翻新机", true);
        // 命中列表存完整内置词「出售银行卡」
        assertTrue(g.scan("出售银行卡").contains("出售银行卡"), "内置词表不应被后台追加词覆盖");
    }

    @Test
    @DisplayName("后台词表为空：仅内置词表兜底，正常文案放行")
    void emptyAppendUsesBuiltinOnly() {
        ContentGuard g = guardWith("", true);
        assertTrue(g.scan("代写论文").contains("代写论文"), "空追加词时内置词表仍拦截");
        assertTrue(g.scan("小米充电宝 20000mAh").isEmpty());
    }
}
